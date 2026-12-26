#!/usr/bin/env bash
# Runs the commands of the adocent JAR this checkout builds over repositories whose layout a command
# once failed on.
#
# The Maven tests run adocent over repositories they make at ordinary paths. This script runs the
# packaged JAR the way a reader runs it, with the Git of the machine, for a repository whose path
# holds a colon, one whose path holds a comma and a space, a linked Git worktree, and a Git
# submodule. Each of them is linted, has its rules listed, and is converted to HTML, PDF and DOCX. A
# run that ends in an operational failure fails the script.
#
# Build the JAR from this checkout first, then run the script from anywhere:
#
#   mvn clean package
#   .github/scripts/verify-unusual-layouts.sh
#
# The repositories are made under target/unusual-layouts/ of the checkout and left there for reading.
# The Git configuration of the account is replaced by one written there, so no signing key, hook or
# template of the account takes part in a commit made here.

set -euo pipefail

BUILT_JAR='adocent-standalone/target/adocent.jar'

report() {
    printf '%s\n' "$1"
}

fail() {
    printf '%s\n' "$1" >&2
    exit 1
}

# Copies the JAR beside the repositories, so a rebuild of target/ by anything else leaves the JAR
# under test as it was.
copied_jar() {
    [[ -s "${BUILT_JAR}" ]] || fail "No ${BUILT_JAR} was built. Build it first: mvn clean package"
    cp "${BUILT_JAR}" "${JAR}"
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
# document.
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
    converted "$1" "$2" html pdf docx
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
    [[ "$#" -eq 0 ]] || fail "Usage: $0"
    cd "$(dirname "$0")/../.."
    WORK="${PWD}/target/unusual-layouts"
    JAR="${WORK}/adocent.jar"
    rm -rf "${WORK}"
    mkdir -p "${WORK}"
    copied_jar
    isolated_git
    colon
    comma
    worktree
    submodule
    report 'Every command completed over every layout'
}

main "$@"
