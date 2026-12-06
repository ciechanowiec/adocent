#!/usr/bin/env bash
# Runs the commands of the adocent JAR this checkout builds over repositories whose layout a command
# once failed on.
#
# The Maven tests stand a scripted program in for docker, because nothing adocent contributes to its
# own verification may require a running Docker daemon. What such a program can't show is whether
# the real Docker and the real Git inside the runtime image accept what adocent hands them. This
# script shows that, for a repository whose path holds a colon, one whose path holds a comma and a
# space, a linked Git worktree, and a Git submodule. Each of them is linted, has its rules listed and
# is converted to HTML and PDF, which the JAR performs on the host, and is converted to DOCX, which it
# hands to the runtime image.
# A run that ends in an operational failure fails the script.
#
# Build the runtime image from this checkout first, then run the script from anywhere:
#
#   mvn clean package
#   docker build --tag adocent:verify .
#   .github/scripts/verify-unusual-layouts.sh adocent:verify
#
# The JAR is pinned the way ./install.sh pins it, to the ID the local image store gives the image, so
# no registry is asked about it. Pinning repackages target/adocent.jar without running the tests,
# which the build of the image already ran over the same sources.
#
# The repositories are made under target/unusual-layouts/ of the checkout and left there for reading.
# Docker Desktop and Colima share the home directory with their virtual machine, and not the system
# temporary directory, so a repository made there could not be mounted. The Git configuration of the
# account is replaced by one written there, so no signing key, hook or template of the account takes
# part in a commit made here.

set -euo pipefail

report() {
    printf '%s\n' "$1"
}

fail() {
    printf '%s\n' "$1" >&2
    exit 1
}

# Pins the JAR to the image the given tag names, and copies it beside the repositories, so the
# rebuild of target/ by anything else leaves the JAR under test as it was.
pinned_jar() {
    local image
    image="$(docker image inspect --format '{{.Id}}' "$1")" ||
        fail "Docker knows no image tagged $1. Build it first: docker build --tag $1 ."
    [[ "${image}" =~ ^sha256:[0-9a-f]{64}$ ]] ||
        fail "Docker reported ${image} for the image tagged $1, which names no image"
    report "Pinning the JAR to the runtime image ${image}"
    mvn --batch-mode --no-transfer-progress --quiet package -DskipTests "-Dadocent.runtime.image=${image}"
    cp target/adocent.jar "${JAR}"
}

isolated_git() {
    cat > "${WORK}/gitconfig" <<'CONFIGURATION'
[user]
    name = adocent
    email = adocent@example.invalid
[commit]
    gpgsign = false
[init]
    defaultBranch = main
[protocol "file"]
    allow = always
CONFIGURATION
    export GIT_CONFIG_GLOBAL="${WORK}/gitconfig"
    export GIT_CONFIG_NOSYSTEM=1
}

# A writing project holding one short document, with everything committed, so a worktree or a
# submodule made from it carries the files too. The repository is created before init runs, because
# init works on the repository holding the directory it is started in, and the checkout around
# target/ is one.
project() {
    mkdir -p "$1"
    git -C "$1" init --quiet
    (cd "$1" && java -jar "${JAR}" init > /dev/null)
    printf '%s\n' '= Unusual Layouts' '' 'This document checks one repository layout.' > "$1/README.adoc"
    git -C "$1" add --all
    git -C "$1" commit --quiet -m 'Add the writing project'
}

# Lints the document, lists the rules and converts the document. Lint answers 1 when it finds an
# error, which is a completed assessment, and anything above that is a run that could not assess the
# document. A conversion to DOCX is the command that crosses into the runtime image, so it is what
# puts the layout in front of the real Docker and of the Git inside the image.
assessed() {
    local status=0
    (cd "$2" && java -jar "${JAR}" lint README.adoc --json > "${WORK}/answer.json" 2> "${WORK}/diagnostic.txt") ||
        status=$?
    if [[ "${status}" -gt 1 ]] || [[ ! -s "${WORK}/answer.json" ]]; then
        cat "${WORK}/diagnostic.txt" >&2
        fail "Lint could not assess the document of ${1}, and ended with status ${status}"
    fi
    (cd "$2" && java -jar "${JAR}" rules --json > "${WORK}/rules.json" 2> "${WORK}/diagnostic.txt") || {
        cat "${WORK}/diagnostic.txt" >&2
        fail "Listing the rules of ${1} failed"
    }
    converted "$1" "$2" html pdf
    converted "$1" "$2" docx
    report "Lint, rules and conversion completed in ${1}"
}

# Converts the document of a layout to the given formats and checks that each was written.
converted() {
    local name="$1" root="$2"
    shift 2
    local formats=()
    for format in "$@"; do
        formats+=(--to "${format}")
    done
    (cd "${root}" && java -jar "${JAR}" convert README.adoc "${formats[@]}" > /dev/null 2> "${WORK}/diagnostic.txt") || {
        cat "${WORK}/diagnostic.txt" >&2
        fail "Converting the document of ${name} to $* failed"
    }
    for format in "$@"; do
        [[ -s "${root}/README.${format}" ]] || fail "Converting the document of ${name} wrote no README.${format}"
    done
}

colon() {
    local root="${WORK}/Raport 2024:25"
    project "${root}"
    assessed 'a repository whose path holds a colon' "${root}"
}

comma() {
    local root="${WORK}/Notes, drafts"
    project "${root}"
    assessed 'a repository whose path holds a comma and a space' "${root}"
}

worktree() {
    local main="${WORK}/main"
    local linked="${WORK}/linked worktree"
    project "${main}"
    git -C "${main}" worktree add --quiet -b draft "${linked}"
    assessed 'a linked worktree' "${linked}"
}

submodule() {
    local included="${WORK}/included"
    local superproject="${WORK}/superproject"
    project "${included}"
    mkdir -p "${superproject}"
    git -C "${superproject}" init --quiet
    git -C "${superproject}" submodule add --quiet "${included}" document
    git -C "${superproject}" commit --quiet -m 'Add the document as a submodule'
    assessed 'a submodule' "${superproject}/document"
}

main() {
    [[ "$#" -eq 1 ]] || fail "Usage: $0 <tag of the runtime image built from this checkout>"
    cd "$(dirname "$0")/../.."
    WORK="${PWD}/target/unusual-layouts"
    JAR="${WORK}/adocent.jar"
    rm -rf "${WORK}"
    mkdir -p "${WORK}"
    pinned_jar "$1"
    isolated_git
    colon
    comma
    worktree
    submodule
    report 'Every command completed over every layout'
}

main "$@"
