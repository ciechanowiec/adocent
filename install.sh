#!/bin/sh
# The adocent installer, for Linux, macOS, and Windows Subsystem for Linux.
#
# Install adocent for the current account with:
#
#   curl --proto '=https' --tlsv1.2 -fsSL https://raw.githubusercontent.com/ciechanowiec/adocent/main/install.sh | sh
#
# Run from a checkout of the adocent source repository, this installs what that checkout builds. Run
# from anywhere else, it installs the adocent JAR of the latest GitHub Release. Either way it needs
# Java 25 on PATH, which is also what every later run of the installed JAR needs, and unzip.
#
# The JAR carries the libraries offered only under the GNU Lesser General Public License whole, as
# archives of their own, and names them on its class path in adocent-lib beside it. This unpacks
# them there, so that Java reads them as it reads the JAR and the startup cache holds their classes.
#
# A source checkout needs Docker as well. A lint, a rule listing, an HTML or PDF conversion, and a
# preview run in the installed JAR itself, while a conversion that includes DOCX runs inside the
# runtime image, and no image exists for a checkout
# until one is built, so this builds it and pins the installed JAR to the image it built. That is
# what makes a checkout installable and fully runnable before any release has published an image,
# and it is why Docker is refused up front here rather than at the first command that needed it.
#
# The JAR, its libraries and the launcher are put in place by rename inside the target directory, so
# no run ever reads a half-written file, and any failure puts the prior ones back exactly as they
# were. That holds for an interruption too, which is why the signals a reader sends end the run
# through the same exit the undoing hangs on. The last step runs what was just installed, which is
# deliberately late enough that a launcher that cannot run is a failure this script undoes rather
# than something the reader discovers later.
#
# Three paths outside ${HOME}/.local/bin are written: the startup cache and the completion script,
# both under ${HOME}/.local/share/adocent, and one block between two marker lines in the startup file
# of this account's shell. Nothing else is touched. No elevated permission is asked for, nothing
# outside the markers is read or changed, and PATH is left alone: a directory missing from it is
# reported for the reader to act on rather than repaired behind their back.
#
# The startup cache and completion are arranged last and cannot fail the install. By then the JAR
# and the launcher are in place and have answered for themselves, and a launcher without the cache
# starts more slowly but works, as a shell without completion does.
#
# The installer refuses a platform the text recognition of the JAR cannot run on, which is any but
# macOS on Apple Silicon and Linux on x64 or arm64.
#
# Every statement lives in a function until the call on the last line, so a copy that arrives over a
# pipe and stops early defines something and then does nothing.

set -eu

REQUIRED_JAVA='25'
RELEASE_JAR_URL='https://github.com/ciechanowiec/adocent/releases/latest/download/adocent.jar'
RELEASE_DIGEST_URL='https://github.com/ciechanowiec/adocent/releases/latest/download/adocent.jar.sha256'
LOCAL_IMAGE_TAG='ghcr.io/ciechanowiec/adocent:local'

report() {
    printf '%s\n' "$1"
}

fail() {
    printf '%s\n' "$1" >&2
    exit 1
}

# The feature version of the java on PATH. Vendors disagree on the word a version banner opens with,
# so the first run of digits is read rather than a fixed field.
java_feature() {
    java --version 2>/dev/null | head -n 1 | sed -n 's/^[^0-9]*\([0-9][0-9]*\).*/\1/p'
}

# Refuses an unusable Java before anything is read or written. Every later step depends on it: a
# source build compiles for Java 25, and the installed launcher does nothing but start a JVM.
require_java() {
    command -v java >/dev/null 2>&1 || fail "adocent needs Java ${REQUIRED_JAVA}, and no java is on PATH"
    offered="$(java_feature)"
    [ -n "${offered}" ] || fail "adocent needs Java ${REQUIRED_JAVA}, and the java on PATH reports no version"
    [ "${offered}" = "${REQUIRED_JAVA}" ] ||
        fail "adocent needs Java ${REQUIRED_JAVA}, and the java on PATH is Java ${offered}"
    report "Java ${offered} is on PATH"
}

# Refuses a platform the text recognition carries no native library for, before anything is read or
# written. The JAR carries the model runtime for macOS on Apple Silicon and for Linux on x64 and on
# arm64, which Windows Subsystem for Linux is. The platform is read from the java on PATH rather than
# from the shell, because a Java built for Intel processors also runs on a Mac with Apple Silicon, and
# it is the Java that loads the library.
require_platform() {
    settings="$(java -XshowSettings:properties -version 2>&1)" || settings=''
    system="$(printf '%s\n' "${settings}" | sed -n 's/^ *os\.name = //p' | head -n 1)"
    processor="$(printf '%s\n' "${settings}" | sed -n 's/^ *os\.arch = //p' | head -n 1)"
    case "${system}/${processor}" in
        'Mac OS X/aarch64' | 'Linux/amd64' | 'Linux/aarch64')
            ;;
        *)
            fail "adocent runs on macOS with Apple Silicon and on Linux on x64 or arm64, and the java on PATH runs on ${system} ${processor}"
            ;;
    esac
}

require_tool() {
    command -v "$1" >/dev/null 2>&1 || fail "adocent needs $1 to $2, and it is not on PATH"
}

# Refuses an unreachable Docker before anything is read or written, the way an unusable Java is
# refused. Asking the daemon rather than the executable is what answers all three of the questions a
# build has of it: that docker is installed, that a daemon is running, and that this account may
# reach the socket.
require_docker() {
    require_tool docker 'build the runtime image this source repository installs against'
    docker info >/dev/null 2>&1 ||
        fail 'adocent needs a running Docker daemon this account may reach, and reached none'
    report 'A Docker daemon is reachable'
}

# The image carries the JAR, and the JAR names the image, which is one order rather than a circle:
# the copy the image carries has the reference stripped from it by the Dockerfile, so the JAR built
# first and the JAR installed last differ in nothing but the one resource that names the image. That
# is why the second build skips the tests the first already ran over the same sources, and why what
# proves the installed pair is running it, which verify() does a few lines later.
#
# The image is built on every run rather than reused. What a run reuses is the layers, which Docker
# caches, so the installed JAR always names an image built from the sources beside it and a repeat
# install still costs seconds.
jar_from_source_repository() {
    require_tool mvn 'build the adocent JAR from this source repository'
    if [ ! -f target/adocent.jar ]; then
        report 'Building target/adocent.jar'
        mvn --batch-mode --no-transfer-progress clean package
    fi
    report 'Building the runtime image this source repository installs against'
    docker build --tag "${LOCAL_IMAGE_TAG}" .
    image="$(docker image inspect --format '{{.Id}}' "${LOCAL_IMAGE_TAG}")"
    printf '%s' "${image}" | grep -Eq '^sha256:[0-9a-f]{64}$' ||
        fail "Docker reported ${image} for the runtime image it built, which names no image"
    report "Pinning the JAR to the runtime image ${image}"
    mvn --batch-mode --no-transfer-progress package -DskipTests "-Dadocent.runtime.image=${image}"
    report 'Installing the JAR this source repository builds'
    cp target/adocent.jar "$1"
}

# The digest of one file. Linux distributions carry the first of these two tools and macOS carries the
# second, and the two write the same digest of the same bytes.
file_digest() {
    if command -v sha256sum >/dev/null 2>&1; then
        sha256sum "$1" | cut -d ' ' -f 1
    else
        shasum -a 256 "$1" | cut -d ' ' -f 1
    fi
}

# The release that built the JAR published the digest of it beside the JAR, and this reads the two
# back together. What a download is held against is therefore what the release recorded of itself,
# rather than the length of the transfer or the fact that a server answered, so a JAR that arrived
# truncated or from somewhere else is refused here instead of being installed and run. A release
# recording no digest is refused the same way, because a download nothing states the digest of is
# a download nothing was checked about.
jar_from_latest_release() {
    require_tool curl 'download the adocent JAR'
    command -v sha256sum >/dev/null 2>&1 ||
        require_tool shasum 'check the digest of the downloaded adocent JAR'
    report 'Downloading the adocent JAR of the latest GitHub Release'
    curl --proto '=https' --tlsv1.2 -fsSL --output "$1" "${RELEASE_JAR_URL}"
    recorded="$(curl --proto '=https' --tlsv1.2 -fsSL "${RELEASE_DIGEST_URL}" |
        sed -n 's/^\([0-9a-f]\{64\}\).*/\1/p')"
    [ -n "${recorded}" ] || fail 'The latest GitHub Release records no digest for the adocent JAR'
    downloaded="$(file_digest "$1")"
    [ "${downloaded}" = "${recorded}" ] ||
        fail "The downloaded adocent JAR has digest ${downloaded}, and the release records ${recorded}"
    report 'The downloaded JAR carries the digest the release records'
}

# The launcher forwards every argument and every stream to the JAR, together with the options of the
# Java runtime each command is measured fastest under. It names the JAR and the cache the way the reader's
# shell will expand them, so moving a home directory moves all three together.
#
# The cache is named only while it is there. A run that names a cache cannot also train one, and the
# installer trains through this same launcher, so the options a cache is trained under are the ones
# every later run starts with.
launcher_at() {
    cat > "$1" <<'LAUNCHER'
#!/bin/sh
# The adocent launcher, written by the adocent installer.
#
# A lint, a rule listing, a conversion to HTML or PDF, and a preview run in this process. The heap
# stops at 2 GiB rather than at a quarter of the memory of the machine, and JRuby, which the AsciiDoc
# parser runs on, may read memory through sun.misc.Unsafe without a warning on standard error. The startup cache the
# installer trained is read while it is there. A Java updated since then cannot use it, and its
# warnings about that are turned off, so such a run starts the way it would without the cache.
#
# The compiler stops at its first tier, whose code runs a little slower and is ready far sooner,
# because a run lasts seconds. Two runs are the exception. A conversion to PDF sets every line of the
# document through JRuby on one thread for long enough that the second tier pays for itself, and the
# PDF of the manual took about a fifth less time with both. A preview renders and lints the same
# document again on every saved change for as long as it is watched. The cache loads under either
# choice.
#
# Each run gets a temporary directory of its own, which the run removes as it ends together with
# whatever the libraries left in it. Java fixes its temporary directory when it starts, so only the
# command that starts it can choose one.
tier='-XX:TieredStopAtLevel=1'
if [ "${1-}" = watch ]; then
    tier=''
elif [ "${1-}" = convert ]; then
    previous=''
    for argument in "$@"; do
        case "${previous}:${argument}" in
            --to:pdf | -t:pdf | *:--to=pdf | *:-t=pdf | *:-tpdf)
                tier=''
                ;;
            *)
                ;;
        esac
        previous="${argument}"
    done
fi
cache="${HOME}/.local/share/adocent/adocent.aot"
jar="${HOME}/.local/bin/adocent.jar"
if [ -f "${cache}" ]; then
    set -- "-XX:AOTCache=${cache}" '-Xlog:aot*=off' '-Xlog:cds*=off' -jar "${jar}" "$@"
else
    set -- -jar "${jar}" "$@"
fi
temporary="$(mktemp -d "${TMPDIR:-/tmp}/adocent.XXXXXX" 2>/dev/null)" &&
    set -- "-Djava.io.tmpdir=${temporary}" "-Dadocent.temporary=${temporary}" "$@"
exec java -Xmx2g ${tier:+"${tier}"} --sun-misc-unsafe-memory-access=allow "$@"
LAUNCHER
    chmod 755 "$1"
}

# Unpacks the libraries the JAR carries whole into the directory its class path names them in. Each
# library is the archive it was published as, so it is written out unchanged. A JAR that carries none,
# as one released before it carried them does not, is given an empty directory: its class path names
# nothing there, and the directory is all the same what the next install replaces.
libraries_from() {
    mkdir "$2"
    status=0
    unzip -q -j "$1" 'adocent-lib/*' -d "$2" || status=$?
    [ "${status}" -eq 0 ] || [ "${status}" -eq 11 ] ||
        fail "The libraries the adocent JAR carries could not be unpacked, and unzip ended with ${status}"
}

# Builds the JAR, its libraries and the launcher beside where they will live, so that putting them in
# place is a rename on one filesystem and never a copy that another process could catch halfway
# through.
stage() {
    require_tool unzip 'unpack the libraries the adocent JAR carries'
    if [ -f pom.xml ] && [ -f install.sh ] && grep -q '<artifactId>adocent</artifactId>' pom.xml; then
        require_docker
        jar_from_source_repository "${STAGED_JAR}"
    else
        jar_from_latest_release "${STAGED_JAR}"
    fi
    libraries_from "${STAGED_JAR}" "${STAGED_LIBRARIES}"
    launcher_at "${STAGED_LAUNCHER}"
}

# Moves the prior installation aside and the staged one in. Each of the six renames records that it
# happened, and it records it only after it happened, because undoing is reading those six records
# back. A record set before its rename would have a failed first rename claim a backup that does not
# exist, and undoing that claim deletes the very files this script exists to keep.
replace() {
    if [ -e "${JAR}" ]; then
        mv "${JAR}" "${BACKUP_JAR}"
        JAR_BACKED='yes'
    fi
    if [ -e "${LAUNCHER}" ]; then
        mv "${LAUNCHER}" "${BACKUP_LAUNCHER}"
        LAUNCHER_BACKED='yes'
    fi
    if [ -e "${LIBRARIES}" ]; then
        mv "${LIBRARIES}" "${BACKUP_LIBRARIES}"
        LIBRARIES_BACKED='yes'
    fi
    mv "${STAGED_JAR}" "${JAR}"
    JAR_PLACED='yes'
    mv "${STAGED_LIBRARIES}" "${LIBRARIES}"
    LIBRARIES_PLACED='yes'
    mv "${STAGED_LAUNCHER}" "${LAUNCHER}"
    LAUNCHER_PLACED='yes'
}

# Puts the account back where it was. Each half is undone from what was recorded of it: what this run
# put in place is taken away, and what this run moved aside is moved back. A file neither placed nor
# backed is a file this run never reached, and it is left exactly as it was found. An account that had
# no adocent before is left with none, which is that account's prior state just as much as a restored
# pair is another account's.
restore() {
    [ "${JAR_PLACED}" = 'no' ] || rm -f "${JAR}"
    [ "${JAR_BACKED}" = 'no' ] || mv "${BACKUP_JAR}" "${JAR}"
    [ "${LIBRARIES_PLACED}" = 'no' ] || rm -rf "${LIBRARIES}"
    [ "${LIBRARIES_BACKED}" = 'no' ] || mv "${BACKUP_LIBRARIES}" "${LIBRARIES}"
    [ "${LAUNCHER_PLACED}" = 'no' ] || rm -f "${LAUNCHER}"
    [ "${LAUNCHER_BACKED}" = 'no' ] || mv "${BACKUP_LAUNCHER}" "${LAUNCHER}"
}

# Runs on every exit, successful or not. Only a run that got as far as replacing anything has anything
# to undo, so a Java-version, download, build, or staging failure leaves the prior pair untouched
# rather than restored, and reaches the same end by not having started.
cleanup() {
    if [ "${INSTALLED}" = 'no' ] && {
        [ "${JAR_BACKED}" = 'yes' ] || [ "${LIBRARIES_BACKED}" = 'yes' ] ||
            [ "${LAUNCHER_BACKED}" = 'yes' ] || [ "${JAR_PLACED}" = 'yes' ] ||
            [ "${LIBRARIES_PLACED}" = 'yes' ] || [ "${LAUNCHER_PLACED}" = 'yes' ]
    }; then
        restore
        printf '%s\n' 'The prior adocent JAR, libraries and launcher were put back.' >&2
    fi
    rm -f "${STAGED_JAR}" "${STAGED_LAUNCHER}" "${BACKUP_JAR}" "${BACKUP_LAUNCHER}"
    rm -rf "${STAGED_LIBRARIES}" "${BACKUP_LIBRARIES}"
    [ ! -e "${STAGED_CACHE}" ] || rm -f "${STAGED_CACHE}"
    [ -z "${STAGED_STARTUP}" ] || rm -f "${STAGED_STARTUP}"
    [ -z "${TRAINING}" ] || rm -rf "${TRAINING}"
}

# Asks the launcher that was just installed for the version it reports. A launcher that cannot start
# the JAR fails here, while the prior pair is still one rename away.
#
# That report names the runtime image on a second line, and names nothing where the JAR carries no
# image it could start. Counting the lines therefore reads the whole of what was just installed: the
# launcher starts, the JAR answers, and the image the JAR would cross into is one it has.
verify() {
    report 'Verifying the installation'
    reported="$("${LAUNCHER}" --version)" || fail 'The installed adocent launcher did not run'
    named="$(printf '%s\n' "${reported}" | sed -n '2p')"
    [ -n "${named}" ] ||
        fail 'The installed adocent JAR names no runtime image and can run no container command'
    report "The installed adocent runs the runtime image ${named}"
}

# The startup cache holds the classes a lint loads, already read and linked, so a run starts without
# doing that work again. A cache belongs to one JAR and one Java, which is why it is trained here on
# the machine that runs it rather than shipped. The cache of the JAR this replaced is removed first,
# because it fits no longer and because a launcher that finds a cache names it, and a run naming a
# cache trains none.
#
# The training run is a lint of the writing guideline in a project initialized for it, the run the
# runtime image trains its own cache with. It reads no configuration of this account: the project is
# a fresh directory of its own, and Git is started with no configuration of the machine or the
# account and with an identity of its own, so no hook, signing key or ignore rule of the reader's
# takes part. A finding is what that lint is expected to answer with, so its exit code 1 counts as
# a completed run. The cache is written beside where it will live and put in place by rename, so no
# launcher ever reads half of one.
train_cache() {
    CACHE_TRAINED='no'
    [ ! -e "${CACHE}" ] || rm -f "${CACHE}" || return 0
    mkdir -p "${SHARE_DIR}" || return 0
    TRAINING="$(mktemp -d "${TMPDIR:-/tmp}/adocent-cache.XXXXXX")" || return 0
    (
        cd "${TRAINING}" || exit 1
        export GIT_CONFIG_NOSYSTEM=1 GIT_CONFIG_GLOBAL=/dev/null
        export GIT_AUTHOR_NAME=adocent GIT_AUTHOR_EMAIL=adocent@localhost
        export GIT_COMMITTER_NAME=adocent GIT_COMMITTER_EMAIL=adocent@localhost
        "${LAUNCHER}" init >/dev/null 2>&1 || exit 1
        status=0
        JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+${JAVA_TOOL_OPTIONS} }-XX:AOTCacheOutput=${STAGED_CACHE}" \
            "${LAUNCHER}" lint README-guideline-writing.adoc --json >/dev/null 2>&1 || status=$?
        [ "${status}" -le 1 ]
    ) || return 0
    [ -s "${STAGED_CACHE}" ] || return 0
    mv "${STAGED_CACHE}" "${CACHE}" || return 0
    CACHE_TRAINED='yes'
}

prepare_cache() {
    report 'Training the startup cache'
    train_cache
    if [ "${CACHE_TRAINED}" = 'yes' ]; then
        report "The startup cache is written to ${CACHE}"
    else
        report 'The startup cache could not be trained, so adocent starts without it'
    fi
}

# The completion script is generated by the JAR that was just installed rather than written out here,
# so what a shell completes is the grammar that copy of adocent parses with, and no edit to the
# grammar can leave the two disagreeing. A JAR that produced nothing is reported and passed over: the
# redirection empties the file before adocent runs, so the empty file is taken away again rather than
# left for a shell to read.
write_completion() {
    COMPLETION_WRITTEN='no'
    mkdir -p "${SHARE_DIR}" || return 0
    if "${LAUNCHER}" completion > "${COMPLETION}" 2>/dev/null && [ -s "${COMPLETION}" ]; then
        COMPLETION_WRITTEN='yes'
    else
        rm -f "${COMPLETION}" || :
    fi
}

# The startup file of the shell this account runs. A shell nothing here recognizes is given the file
# every POSIX shell reads, which is the one place a block can go without guessing further.
startup_file() {
    case "${SHELL:-}" in
        */zsh)
            printf '%s' "${HOME}/.zshrc"
            ;;
        */bash)
            printf '%s' "${HOME}/.bashrc"
            ;;
        *)
            printf '%s' "${HOME}/.profile"
            ;;
    esac
}

# Puts the block between its two markers, taking out whatever pair of markers is already there, so
# that installing again leaves one block rather than a stack of them. Nothing outside the markers is
# read or changed, which is what lets a reader keep the rest of that file to themselves.
#
# The script is written for bash. A zsh shell reads it after bashcompinit, which is what the block
# arranges before sourcing it, and which is why one script serves both shells.
enable_completion() {
    COMPLETION_ENABLED='no'
    STARTUP="$(startup_file)"
    printf '' >> "${STARTUP}" || return 0
    if grep -qF "${BLOCK_START}" "${STARTUP}"; then
        STAGED_STARTUP="${STARTUP}.adocent.staged.$$"
        sed "/${BLOCK_START}/,/${BLOCK_END}/d" "${STARTUP}" > "${STAGED_STARTUP}" || return 0
        mv "${STAGED_STARTUP}" "${STARTUP}" || return 0
    fi
    cat >> "${STARTUP}" <<'BLOCK' || return 0
# >>> adocent >>>
# Written by the adocent installer. Remove this block and the two marker lines around it to undo.
if [ -f "${HOME}/.local/share/adocent/adocent_completion" ]; then
    if [ -n "${ZSH_VERSION:-}" ]; then
        autoload -U +X bashcompinit 2>/dev/null && bashcompinit 2>/dev/null
    fi
    . "${HOME}/.local/share/adocent/adocent_completion"
fi
# <<< adocent <<<
BLOCK
    COMPLETION_ENABLED='yes'
}

# Arranges completion without ever failing the install. The JAR and the launcher are in place and
# have answered for themselves by now, so whatever part of completion did not happen is reported as
# that one thing rather than undoing everything that did. Each helper records its outcome and
# handles its own failures, so optional work never disables error handling in a called function.
complete_in_shell() {
    write_completion
    if [ "${COMPLETION_WRITTEN}" = 'no' ]; then
        report 'The installed adocent wrote no completion script, so completion was skipped'
        return 0
    fi
    enable_completion
    if [ "${COMPLETION_ENABLED}" = 'yes' ]; then
        report "Shell completion is written to ${COMPLETION} and read from ${STARTUP}"
    else
        report "Shell completion is written to ${COMPLETION}, and no startup file was changed"
    fi
}

path_guidance() {
    case ":${PATH:-}:" in
        *":${BIN_DIR}:"*)
            ;;
        *)
            report "${BIN_DIR} is not on PATH. Put it there with:"
            report "export PATH=\"\$HOME/.local/bin:\$PATH\""
            ;;
    esac
}

main() {
    [ -n "${HOME:-}" ] || fail 'adocent installs for one account, and HOME names none'
    BIN_DIR="${HOME}/.local/bin"
    JAR="${BIN_DIR}/adocent.jar"
    LIBRARIES="${BIN_DIR}/adocent-lib"
    LAUNCHER="${BIN_DIR}/adocent"
    STAGED_JAR="${BIN_DIR}/.adocent.jar.staged.$$"
    STAGED_LIBRARIES="${BIN_DIR}/.adocent-lib.staged.$$"
    STAGED_LAUNCHER="${BIN_DIR}/.adocent.staged.$$"
    BACKUP_JAR="${BIN_DIR}/.adocent.jar.prior.$$"
    BACKUP_LIBRARIES="${BIN_DIR}/.adocent-lib.prior.$$"
    BACKUP_LAUNCHER="${BIN_DIR}/.adocent.prior.$$"
    SHARE_DIR="${HOME}/.local/share/adocent"
    COMPLETION="${SHARE_DIR}/adocent_completion"
    CACHE="${SHARE_DIR}/adocent.aot"
    STAGED_CACHE="${SHARE_DIR}/.adocent.aot.staged.$$"
    TRAINING=''
    BLOCK_START='# >>> adocent >>>'
    BLOCK_END='# <<< adocent <<<'
    STARTUP=''
    STAGED_STARTUP=''
    JAR_BACKED='no'
    LIBRARIES_BACKED='no'
    LAUNCHER_BACKED='no'
    JAR_PLACED='no'
    LIBRARIES_PLACED='no'
    LAUNCHER_PLACED='no'
    INSTALLED='no'
    trap cleanup EXIT
    trap 'exit 130' INT
    trap 'exit 143' TERM
    trap 'exit 129' HUP
    require_java
    require_platform
    mkdir -p "${BIN_DIR}"
    stage
    replace
    verify
    INSTALLED='yes'
    report "adocent is installed at ${LAUNCHER}"
    prepare_cache
    complete_in_shell
    path_guidance
}

main "$@"
