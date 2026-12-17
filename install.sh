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
# Every command runs in the installed JAR itself, so nothing else is installed.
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
# What the installer writes reads like every other adocent command, because it borrows their
# vocabulary rather than inventing one: the marks, colors and spinner of Decoration and SpinnerFrames,
# the decision of Terminal about when to use them, and the tree, next steps and closing line of the
# report init prints. Progress goes to standard output and a refusal to standard error, and each
# stream is decorated on its own terms, so a log captured from one is never littered with the escapes
# meant for the other. Decoration changes how a line looks and never what it says: a plain run writes
# the same words, with a blank where a mark would stand and every step that a spinner would animate
# announced on a line of its own instead. Behind a spinner, what a tool says is kept aside and shown
# only if the step fails, because anything written while a spinner redraws its line would be erased
# by the next frame.
#
# Every statement lives in a function until the call on the last line, so a copy that arrives over a
# pipe and stops early defines something and then does nothing.

set -eu

REQUIRED_JAVA='25'
RELEASE_JAR_URL='https://github.com/ciechanowiec/adocent/releases/latest/download/adocent.jar'
RELEASE_DIGEST_URL='https://github.com/ciechanowiec/adocent/releases/latest/download/adocent.jar.sha256'

# Whether the given stream is decorated, decided the way Terminal decides it for the adocent commands.
# The environment is read before the stream and overrules it: a non-empty NO_COLOR refuses, then a
# CLICOLOR_FORCE other than 0 demands, then CLICOLOR=0 or a dumb terminal refuses. Only a stream that
# no variable answers for is decorated by whether it reaches a terminal. The answer is recorded in
# DECORATED rather than returned, so that deciding never runs where errors are not stopped at.
decide() {
    DECORATED='no'
    if [ -n "${NO_COLOR:-}" ]; then
        return 0
    fi
    if [ -n "${CLICOLOR_FORCE+set}" ] && [ "${CLICOLOR_FORCE}" != '0' ]; then
        DECORATED='yes'
    elif [ "${CLICOLOR:-}" != '0' ] && [ "${TERM:-}" != 'dumb' ] && [ -t "$1" ]; then
        DECORATED='yes'
    fi
}

# Sets the escapes and marks of both streams. An undecorated stream gets empty escapes and a blank of
# the same width in place of each mark, so that every line keeps its column either way.
presentation() {
    ESC="$(printf '\033')"
    decide 1
    if [ "${DECORATED}" = 'yes' ]; then
        OUT_DECORATED='yes'
        RESET="${ESC}[0m"
        BOLD="${ESC}[1m"
        FAINT="${ESC}[2m"
        GREEN="${ESC}[32m"
        YELLOW="${ESC}[33m"
        BLUE="${ESC}[34m"
        CYAN="${ESC}[36m"
        SUCCEEDED='✔ '
        WARNED='⚠ '
        REPLACED='↻ '
    else
        OUT_DECORATED='no'
        RESET=''
        BOLD=''
        FAINT=''
        GREEN=''
        YELLOW=''
        BLUE=''
        CYAN=''
        SUCCEEDED='  '
        WARNED='  '
        REPLACED='  '
    fi
    decide 2
    if [ "${DECORATED}" = 'yes' ]; then
        ERR_RESET="${ESC}[0m"
        ERR_BOLD="${ESC}[1m"
        ERR_FAINT="${ESC}[2m"
        ERR_RED="${ESC}[31m"
        ERR_YELLOW="${ESC}[33m"
        FAILED='✖ '
        RESTORED='↺ '
    else
        ERR_RESET=''
        ERR_BOLD=''
        ERR_FAINT=''
        ERR_RED=''
        ERR_YELLOW=''
        FAILED='  '
        RESTORED='  '
    fi
}

heading() {
    printf '\n  %s%sadocent%s%s installer%s\n' "${BOLD}" "${CYAN}" "${RESET}" "${BOLD}" "${RESET}"
    printf '  %s%s%s\n' "${FAINT}" "$1" "${RESET}"
}

section() {
    printf '\n  %s%s%s\n' "${BOLD}" "$1" "${RESET}"
}

# A completed step, with what proves it written faint after it when there is something to write.
succeeded() {
    if [ -n "${2:-}" ]; then
        printf '  %s%s%s%s  %s%s%s\n' "${GREEN}" "${SUCCEEDED}" "${RESET}" "$1" "${FAINT}" "$2" "${RESET}"
    else
        printf '  %s%s%s%s\n' "${GREEN}" "${SUCCEEDED}" "${RESET}" "$1"
    fi
}

warned() {
    printf '  %s%s%s%s\n' "${YELLOW}" "${WARNED}" "${RESET}" "$1"
}

replaced() {
    printf '  %s%s%s%s\n' "${CYAN}" "${REPLACED}" "${RESET}" "$1"
}

complain() {
    printf '  %s%s%s%s%s%s\n' "${ERR_RED}" "${FAILED}" "${ERR_RESET}" "${ERR_BOLD}" "$1" "${ERR_RESET}" >&2
}

remark() {
    printf '    %s%s%s\n' "${ERR_FAINT}" "$1" "${ERR_RESET}" >&2
}

remark_detail() {
    printf '    %s%-10s%s %s\n' "${ERR_FAINT}" "$1" "${ERR_RESET}" "$2" >&2
}

fail() {
    step_end
    complain "$1"
    exit 1
}

# A path under the home directory, written the way the reader's shell would accept it back.
shown() {
    case "$1" in
        "${HOME}"/*)
            printf '%s/%s' '~' "${1#"${HOME}"/}"
            ;;
        *)
            printf '%s' "$1"
            ;;
    esac
}

now() {
    date +%s
}

# A wait in whole seconds, written in the scales Elapsed writes a wait in: seconds alone below a
# minute, and otherwise the largest whole unit with the one below it beside.
elapsed_since() {
    waited=$(($(now) - $1))
    [ "${waited}" -ge 0 ] || waited=0
    if [ "${waited}" -ge 86400 ]; then
        printf '%dd %dh' "$((waited / 86400))" "$((waited % 86400 / 3600))"
    elif [ "${waited}" -ge 3600 ]; then
        printf '%dh %dm' "$((waited / 3600))" "$((waited % 3600 / 60))"
    elif [ "${waited}" -ge 60 ]; then
        printf '%dm %ds' "$((waited / 60))" "$((waited % 60))"
    else
        printf '%ds' "${waited}"
    fi
}

# A size in the units Bytes writes one in, to a tenth above a thousand bytes.
size_of() {
    bytes="$(wc -c < "$1" 2>/dev/null)" || bytes=0
    bytes=$((bytes + 0))
    if [ "${bytes}" -lt 1000 ]; then
        printf '%d B' "${bytes}"
    elif [ "${bytes}" -lt 1000000 ]; then
        tenths=$(((bytes + 50) / 100))
        printf '%d.%d kB' "$((tenths / 10))" "$((tenths % 10))"
    else
        tenths=$(((bytes + 50000) / 100000))
        printf '%d.%d MB' "$((tenths / 10))" "$((tenths % 10))"
    fi
}

# The width of the terminal a spinner draws on, or 80 where none answers. A spinner line that wrapped
# would leave every earlier frame behind, because erasing a line erases only the last row of it. The
# redirection from the terminal is grouped, because a shell reports a redirection that fails before
# the one that would have silenced the report.
terminal_columns() {
    size=''
    if command -v stty >/dev/null 2>&1; then
        size="$( { stty size < /dev/tty; } 2>/dev/null)" || size=''
    fi
    columns="${size#* }"
    case "${columns}" in
        '' | 0 | *[!0-9]*)
            printf '80'
            ;;
        *)
            printf '%s' "${columns}"
            ;;
    esac
}

# What a spinner writes beside its label as the step goes on: the bytes a download has received, the
# latest line of a build, or a fixed note, cut to the room the line has left.
spinner_extra() {
    case "${STEP_WATCH}" in
        size:*)
            size_of "${STEP_WATCH#size:}"
            ;;
        log:*)
            tail -n 1 "${STEP_WATCH#log:}" 2>/dev/null | sed 's/^\[[A-Z]*\] //' | cut -c "1-${STEP_ROOM}"
            ;;
        note:*)
            printf '%s' "${STEP_WATCH#note:}"
            ;;
        *)
            ;;
    esac
}

spinner_frame() {
    case $(($1 % 10)) in
        0) frame='⠋' ;;
        1) frame='⠙' ;;
        2) frame='⠹' ;;
        3) frame='⠸' ;;
        4) frame='⠼' ;;
        5) frame='⠴' ;;
        6) frame='⠦' ;;
        7) frame='⠧' ;;
        8) frame='⠇' ;;
        *) frame='⠏' ;;
    esac
    extra="$(spinner_extra)"
    took="$(elapsed_since "${STEP_STARTED}")"
    printf '\r%s[2K  %s%s%s %s %s%s%s' "${ESC}" "${CYAN}" "${frame}" "${RESET}" "${STEP_LABEL}" \
        "${FAINT}" "${took}${extra:+  ${extra}}" "${RESET}"
}

# Redraws the spinner until it is stopped, and stops by itself once the installer is gone, so a run
# killed outright leaves no loop behind drawing on the reader's terminal. A frame that cannot be drawn
# ends the loop rather than the install, since the loop runs apart from it.
spinning() {
    ticks=1
    while kill -0 "$1" 2>/dev/null; do
        sleep 0.1
        spinner_frame "${ticks}"
        ticks=$((ticks + 1))
    done
}

# Opens a step that takes long enough to watch. A decorated run draws the first frame at once and
# leaves a loop to draw the rest, while a plain run announces the step on a line of its own.
step_begin() {
    STEP_LABEL="$1"
    STEP_WATCH="${2:-}"
    STEP_STARTED="$(now)"
    if [ "${OUT_DECORATED}" = 'no' ]; then
        printf '    %s\n' "${STEP_LABEL}"
        return 0
    fi
    STEP_ROOM=$(($(terminal_columns) - ${#STEP_LABEL} - 16))
    [ "${STEP_ROOM}" -gt 8 ] || STEP_WATCH=''
    printf '%s[?25l' "${ESC}"
    spinner_frame 0
    spinning "$$" &
    SPINNER="$!"
}

step_end() {
    [ -n "${SPINNER:-}" ] || return 0
    kill "${SPINNER}" 2>/dev/null || :
    wait "${SPINNER}" 2>/dev/null || :
    SPINNER=''
    printf '\r%s[2K%s[?25h' "${ESC}" "${ESC}"
}

# Shows the last lines a tool kept aside, below the refusal they explain.
kept_aside() {
    [ -s "$1" ] || return 0
    tail -n "$2" "$1" | while IFS= read -r line; do
        remark "${line}"
    done
}

# Shows why a build failed. Maven writes its reasons on lines it marks as errors and ends with a
# summary of where to read more, so the marked lines are shown when there are any, and the end of the
# log otherwise.
explained() {
    if grep -q '^\[ERROR\]' "$1"; then
        grep '^\[ERROR\]' "$1" | head -n 20 | while IFS= read -r line; do
            remark "${line}"
        done
    else
        kept_aside "$1" 20
    fi
}

# Refuses an unusable Java before anything is read or written. Every later step depends on it: a
# source build compiles for Java 25, and the installed launcher does nothing but start a JVM. The
# banner is read once, because the feature version and what is shown of the Java come from it alike.
# Vendors disagree on the word a banner opens with, so the first run of digits is read rather than a
# fixed field.
require_java() {
    command -v java >/dev/null 2>&1 || fail "adocent needs Java ${REQUIRED_JAVA}, and no java is on PATH"
    banner="$(java --version 2>/dev/null | head -n 1)" || banner=''
    offered="$(printf '%s\n' "${banner}" | sed -n 's/^[^0-9]*\([0-9][0-9]*\).*/\1/p')"
    found="$(command -v java)"
    if [ -z "${offered}" ]; then
        complain "adocent needs Java ${REQUIRED_JAVA}, and the java on PATH reports no version"
        remark_detail 'Found' "${found}"
        exit 1
    fi
    if [ "${offered}" != "${REQUIRED_JAVA}" ]; then
        complain "adocent needs Java ${REQUIRED_JAVA}, and the java on PATH is Java ${offered}"
        remark_detail 'Found' "${found}"
        exit 1
    fi
    succeeded "Java ${offered}" "${banner}"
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
        'Mac OS X/aarch64')
            succeeded 'Platform' 'macOS · Apple Silicon'
            ;;
        'Linux/amd64')
            succeeded 'Platform' 'Linux · x64'
            ;;
        'Linux/aarch64')
            succeeded 'Platform' 'Linux · arm64'
            ;;
        *)
            fail "adocent runs on macOS with Apple Silicon and on Linux on x64 or arm64, and the java on PATH runs on ${system} ${processor}"
            ;;
    esac
}

require_tool() {
    command -v "$1" >/dev/null 2>&1 || fail "adocent needs $1 to $2, and it is not on PATH"
}

# A checkout that has already built its JAR is installed from that JAR, and one that has not is built
# first. Running the installed JAR is what proves it, which verify() does a few steps later.
#
# A decorated run keeps the build log aside and shows its latest line beside the spinner. The log is
# kept outside target, which the build begins by deleting, and it outlives a failed build so that the
# reader can read all of it, while a build that succeeds takes it away again.
jar_from_source_repository() {
    if [ -f target/adocent.jar ]; then
        succeeded 'Using target/adocent.jar' 'built already'
    else
        require_tool mvn 'build the adocent JAR from this source repository'
        if [ "${OUT_DECORATED}" = 'yes' ]; then
            BUILD_LOG="$(mktemp "${TMPDIR:-/tmp}/adocent-build.XXXXXX")"
            step_begin 'Building with Maven' "log:${BUILD_LOG}"
            status=0
            mvn --batch-mode --no-transfer-progress clean package > "${BUILD_LOG}" 2>&1 || status=$?
            step_end
            if [ "${status}" -ne 0 ]; then
                BUILD_LOG_KEPT='yes'
                complain 'Maven could not build target/adocent.jar'
                explained "${BUILD_LOG}"
                remark_detail 'Full log' "${BUILD_LOG}"
                exit 1
            fi
        else
            step_begin 'Building with Maven'
            mvn --batch-mode --no-transfer-progress clean package || fail 'Maven could not build target/adocent.jar'
        fi
        took="$(elapsed_since "${STEP_STARTED}")"
        succeeded 'Built target/adocent.jar' "${took}"
    fi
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

# A digest shortened to the two ends a reader compares by eye.
digest_shown() {
    first="${1%"${1#????????}"}"
    last="${1#"${1%????}"}"
    printf 'sha256 %s...%s' "${first}" "${last}"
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
    step_begin 'Downloading adocent.jar' "size:$1"
    status=0
    if [ "${OUT_DECORATED}" = 'yes' ]; then
        curl --proto '=https' --tlsv1.2 -fsSL --output "$1" "${RELEASE_JAR_URL}" 2>> "${STEP_LOG}" || status=$?
    else
        curl --proto '=https' --tlsv1.2 -fsSL --output "$1" "${RELEASE_JAR_URL}" || status=$?
    fi
    step_end
    if [ "${status}" -ne 0 ]; then
        complain 'The adocent JAR of the latest GitHub Release could not be downloaded'
        kept_aside "${STEP_LOG}" 5
        exit 1
    fi
    size="$(size_of "$1")"
    took="$(elapsed_since "${STEP_STARTED}")"
    succeeded 'Downloaded the latest release' "${size} · ${took}"
    if [ "${OUT_DECORATED}" = 'yes' ]; then
        answer="$(curl --proto '=https' --tlsv1.2 -fsSL "${RELEASE_DIGEST_URL}" 2>> "${STEP_LOG}")" || answer=''
    else
        answer="$(curl --proto '=https' --tlsv1.2 -fsSL "${RELEASE_DIGEST_URL}")" || answer=''
    fi
    recorded="$(printf '%s\n' "${answer}" | sed -n 's/^\([0-9a-f]\{64\}\).*/\1/p')"
    [ -n "${recorded}" ] || fail 'The latest GitHub Release records no digest for the adocent JAR'
    downloaded="$(file_digest "$1")"
    [ "${downloaded}" = "${recorded}" ] ||
        fail "The downloaded adocent JAR has digest ${downloaded}, and the release records ${recorded}"
    shortened="$(digest_shown "${recorded}")"
    succeeded 'The downloaded JAR carries the digest the release records' "${shortened}"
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
# Every command runs in this process. The heap stops at 2 GiB rather than at a quarter of the memory
# of the machine, and JRuby, which the AsciiDoc parser runs on, may read memory through
# sun.misc.Unsafe without a warning on standard error. The startup cache the installer trained is
# read while it is there. A Java updated since then cannot use it, and its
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

# How many libraries a directory holds, written as a count of them.
libraries_counted() {
    count=0
    for library in "$1"/*; do
        [ -e "${library}" ] || continue
        count=$((count + 1))
    done
    case "${count}" in
        0)
            printf 'no libraries'
            ;;
        1)
            printf '1 library'
            ;;
        *)
            printf '%d libraries' "${count}"
            ;;
    esac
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
    LIBRARY_COUNT="$(libraries_counted "$2")"
    succeeded "Unpacked ${LIBRARY_COUNT}" "${SHOWN_LIBRARIES}"
}

# Builds the JAR beside where it will live, so that putting it in place is a rename on one filesystem
# and never a copy that another process could catch halfway through.
fetch() {
    require_tool unzip 'unpack the libraries the adocent JAR carries'
    if [ "${SOURCE}" = 'repository' ]; then
        section 'Preparing adocent'
        jar_from_source_repository "${STAGED_JAR}"
    else
        section 'Fetching adocent'
        jar_from_latest_release "${STAGED_JAR}"
    fi
}

# Asks the launcher already in place what version it is, for the line that says what this install
# replaced. Nothing depends on the answer, so a launcher that cannot give one is passed over, and
# anything but the characters a version is spelt with is not repeated on the reader's terminal.
prior_version() {
    [ -x "${LAUNCHER}" ] || return 0
    answer="$("${LAUNCHER}" --version 2>/dev/null | head -n 1)" || answer=''
    case "${answer}" in
        '' | *[!0-9A-Za-z.+-]*)
            ;;
        *)
            PRIOR_VERSION="${answer}"
            ;;
    esac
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

# Says what a run that did not finish leaves this account with. A run that moved something aside put
# it back, one that only placed something took it away, and one that reached neither changed nothing,
# which is said in the words that fit whether there was an adocent here before.
undone() {
    if [ "${JAR_BACKED}" = 'yes' ] || [ "${LIBRARIES_BACKED}" = 'yes' ] || [ "${LAUNCHER_BACKED}" = 'yes' ]; then
        printf '  %s%s%s%s%s%s\n' "${ERR_YELLOW}" "${RESTORED}" "${ERR_RESET}" "${ERR_BOLD}" \
            "Restored the prior adocent${PRIOR_VERSION:+ ${PRIOR_VERSION}} JAR, libraries and launcher" \
            "${ERR_RESET}" >&2
    elif [ "${JAR_PLACED}" = 'yes' ] || [ "${LIBRARIES_PLACED}" = 'yes' ] || [ "${LAUNCHER_PLACED}" = 'yes' ]; then
        printf '  %s%s%s%s%s%s\n' "${ERR_YELLOW}" "${RESTORED}" "${ERR_RESET}" "${ERR_BOLD}" \
            'Removed the partial installation' "${ERR_RESET}" >&2
    elif [ "${PRIOR_PRESENT}" = 'yes' ]; then
        remark 'The installed adocent was not changed.'
    else
        remark 'Nothing was installed.'
    fi
}

# Runs on every exit, successful or not. Only a run that got as far as replacing anything has anything
# to undo, so a Java-version, download, build, or staging failure leaves the prior pair untouched
# rather than restored, and reaches the same end by not having started.
cleanup() {
    step_end
    [ "${INTERRUPTED}" = 'no' ] || complain 'Interrupted'
    if [ "${INSTALLED}" = 'no' ]; then
        if [ "${JAR_BACKED}" = 'yes' ] || [ "${LIBRARIES_BACKED}" = 'yes' ] ||
            [ "${LAUNCHER_BACKED}" = 'yes' ] || [ "${JAR_PLACED}" = 'yes' ] ||
            [ "${LIBRARIES_PLACED}" = 'yes' ] || [ "${LAUNCHER_PLACED}" = 'yes' ]; then
            restore
        fi
        undone
    fi
    rm -f "${STAGED_JAR}" "${STAGED_LAUNCHER}" "${BACKUP_JAR}" "${BACKUP_LAUNCHER}"
    rm -rf "${STAGED_LIBRARIES}" "${BACKUP_LIBRARIES}"
    [ ! -e "${STAGED_CACHE}" ] || rm -f "${STAGED_CACHE}"
    [ -z "${STAGED_STARTUP}" ] || rm -f "${STAGED_STARTUP}"
    [ -z "${TRAINING}" ] || rm -rf "${TRAINING}"
    [ -z "${STEP_LOG}" ] || rm -f "${STEP_LOG}"
    [ -z "${BUILD_LOG}" ] || [ "${BUILD_LOG_KEPT}" = 'yes' ] || rm -f "${BUILD_LOG}"
}

interrupted() {
    INTERRUPTED='yes'
    exit "$1"
}

# Asks the launcher that was just installed for the version it reports. A launcher that cannot start
# the JAR fails here, while the prior pair is still one rename away.
verify() {
    VERSION="$("${LAUNCHER}" --version)" || fail 'The installed adocent launcher did not run'
    succeeded "The installed adocent reports version ${VERSION}"
    if [ "${PRIOR_PRESENT}" = 'yes' ]; then
        if [ -z "${PRIOR_VERSION}" ]; then
            replaced "Replaced the prior adocent with ${VERSION}"
        elif [ "${PRIOR_VERSION}" = "${VERSION}" ]; then
            replaced "Reinstalled adocent ${VERSION}"
        else
            replaced "Replaced adocent ${PRIOR_VERSION} with ${VERSION}"
        fi
    fi
}

install_staged() {
    section 'Installing'
    libraries_from "${STAGED_JAR}" "${STAGED_LIBRARIES}"
    launcher_at "${STAGED_LAUNCHER}"
    prior_version
    replace
    verify
}

# The startup cache holds the classes a lint loads, already read and linked, so a run starts without
# doing that work again. A cache belongs to one JAR and one Java, which is why it is trained here on
# the machine that runs it rather than shipped. The cache of the JAR this replaced is removed first,
# because it fits no longer and because a launcher that finds a cache names it, and a run naming a
# cache trains none.
#
# The training run is a lint of the writing guideline in a project initialized for it. It reads no
# configuration of this account: the project is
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
    step_begin 'Training the startup cache' 'note:lints a sample document once'
    train_cache
    step_end
    if [ "${CACHE_TRAINED}" = 'yes' ]; then
        took="$(elapsed_since "${STEP_STARTED}")"
        succeeded 'Trained the startup cache' "${took}"
    else
        warned 'The startup cache could not be trained, so adocent starts without it'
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
        warned 'The installed adocent wrote no completion script, so completion was skipped'
        return 0
    fi
    enable_completion
    SHOWN_STARTUP="$(shown "${STARTUP}")"
    if [ "${COMPLETION_ENABLED}" = 'yes' ]; then
        succeeded 'Enabled shell completion' "read from ${SHOWN_STARTUP}"
    else
        warned "Shell completion is written to ${SHOWN_COMPLETION}, and no startup file was changed"
    fi
}

finish() {
    section 'Finishing'
    prepare_cache
    complete_in_shell
    case ":${PATH:-}:" in
        *":${BIN_DIR}:"*)
            ON_PATH='yes'
            ;;
        *)
            ON_PATH='no'
            warned "${SHOWN_BIN} is not on PATH"
            ;;
    esac
}

# One entry of the tree, its name padded before it is colored so that the notes beside the names line
# up whatever the escapes around them add.
entry() {
    if [ -z "$4" ]; then
        printf '  %s%s%s%s%s%s\n' "${FAINT}" "$1" "${RESET}" "$2" "$3" "${RESET}"
        return 0
    fi
    padded="$(printf '%-20s' "$3")"
    printf '  %s%s%s%s%s%s%s%s%s\n' "${FAINT}" "$1" "${RESET}" "$2" "${padded}" "${RESET}" \
        "${FAINT}" "$4" "${RESET}"
}

# Draws what is now installed the way init draws a project: directories in bold blue, each file with
# a faint note of what it is, and only the files this run really left in place.
tree() {
    directory="${BOLD}${BLUE}"
    printf '\n  %s%s/%s\n' "${directory}" "${SHOWN_LOCAL}" "${RESET}"
    shared='no'
    if [ "${CACHE_TRAINED}" = 'yes' ] || [ "${COMPLETION_WRITTEN}" = 'yes' ]; then
        shared='yes'
    fi
    if [ "${shared}" = 'yes' ]; then
        entry '├── ' "${directory}" 'bin/' ''
        rail='│   '
    else
        entry '└── ' "${directory}" 'bin/' ''
        rail='    '
    fi
    entry "${rail}├── " '' 'adocent' 'launcher'
    entry "${rail}├── " '' 'adocent.jar' "${VERSION}"
    entry "${rail}└── " "${directory}" 'adocent-lib/' "${LIBRARY_COUNT}"
    [ "${shared}" = 'yes' ] || return 0
    entry '└── ' "${directory}" 'share/adocent/' ''
    if [ "${CACHE_TRAINED}" = 'yes' ] && [ "${COMPLETION_WRITTEN}" = 'yes' ]; then
        entry '    ├── ' '' 'adocent.aot' 'startup cache'
    elif [ "${CACHE_TRAINED}" = 'yes' ]; then
        entry '    └── ' '' 'adocent.aot' 'startup cache'
    fi
    if [ "${COMPLETION_WRITTEN}" = 'yes' ]; then
        if [ "${COMPLETION_ENABLED}" = 'yes' ]; then
            entry '    └── ' '' 'adocent_completion' "read from ${SHOWN_STARTUP}"
        else
            entry '    └── ' '' 'adocent_completion' 'read by no startup file'
        fi
    fi
}

next_step() {
    STEP_NUMBER=$((STEP_NUMBER + 1))
    if [ -n "${2:-}" ]; then
        padded="$(printf '%-32s' "$1")"
        printf '    %d. %s%s%s%s\n' "${STEP_NUMBER}" "${padded}" "${CYAN}" "$2" "${RESET}"
    else
        printf '    %d. %s\n' "${STEP_NUMBER}" "$1"
    fi
}

# The commands that come next, as init lists them for a project: the one that puts adocent within
# reach, when it is not yet, and then the first two a writer runs.
next_steps() {
    STEP_NUMBER=0
    printf '\n  %sNext steps%s\n' "${BOLD}" "${RESET}"
    if [ "${ON_PATH}" = 'no' ]; then
        next_step "Put ${SHOWN_BIN} on PATH:" "export PATH=\"\$HOME/.local/bin:\$PATH\""
    fi
    [ "${COMPLETION_ENABLED}" = 'no' ] || next_step 'Open a new shell to load completion'
    next_step 'In an empty project directory:' 'adocent init'
    next_step 'Check the document:' 'adocent lint README.adoc'
}

summary() {
    tree
    next_steps
    printf '\n  %s%s%s%s%s%s\n' "${GREEN}" "${SUCCEEDED}" "${RESET}" "${GREEN}" "Installed adocent ${VERSION}" "${RESET}"
    took="$(elapsed_since "${STARTED}")"
    printf '    %s%s%s\n' "${FAINT}" "Install took ${took}" "${RESET}"
}

main() {
    STARTED="$(date +%s)"
    presentation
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
    SHOWN_BIN="$(shown "${BIN_DIR}")"
    SHOWN_LIBRARIES="$(shown "${LIBRARIES}")"
    SHOWN_COMPLETION="$(shown "${COMPLETION}")"
    SHOWN_LOCAL="$(shown "${HOME}/.local")"
    SHOWN_STARTUP=''
    ON_PATH='yes'
    CACHE="${SHARE_DIR}/adocent.aot"
    STAGED_CACHE="${SHARE_DIR}/.adocent.aot.staged.$$"
    TRAINING=''
    BLOCK_START='# >>> adocent >>>'
    BLOCK_END='# <<< adocent <<<'
    STARTUP=''
    STAGED_STARTUP=''
    SPINNER=''
    STEP_LOG=''
    BUILD_LOG=''
    BUILD_LOG_KEPT='no'
    PRIOR_VERSION=''
    PRIOR_PRESENT='no'
    VERSION=''
    LIBRARY_COUNT=''
    CACHE_TRAINED='no'
    COMPLETION_WRITTEN='no'
    COMPLETION_ENABLED='no'
    JAR_BACKED='no'
    LIBRARIES_BACKED='no'
    LAUNCHER_BACKED='no'
    JAR_PLACED='no'
    LIBRARIES_PLACED='no'
    LAUNCHER_PLACED='no'
    INSTALLED='no'
    INTERRUPTED='no'
    if [ -e "${JAR}" ] || [ -e "${LAUNCHER}" ]; then
        PRIOR_PRESENT='yes'
    fi
    trap cleanup EXIT
    trap 'interrupted 130' INT
    trap 'interrupted 143' TERM
    trap 'interrupted 129' HUP
    if [ -f pom.xml ] && [ -f install.sh ] && grep -q '<artifactId>adocent</artifactId>' pom.xml; then
        SOURCE='repository'
        heading 'Installing what this source repository builds'
    else
        SOURCE='release'
        heading 'Installing the latest GitHub Release'
    fi
    section 'Checking prerequisites'
    require_java
    require_platform
    mkdir -p "${BIN_DIR}"
    [ "${OUT_DECORATED}" = 'no' ] || STEP_LOG="$(mktemp "${TMPDIR:-/tmp}/adocent-install.XXXXXX")"
    fetch
    install_staged
    INSTALLED='yes'
    finish
    summary
}

main "$@"
