#!/bin/sh
# Writes the lock of the libraries adocent runs with.
#
# Reads the list the dependency plugin wrote, whose lines name the coordinates of a library, its scope
# and the file it was resolved to, and writes one line for each library: the SHA-256 digest of that
# file, a space, and the coordinates in the form group:artifact:extension[:classifier]:version. The
# order is the order of the class path, because a resource two libraries carry is read from the first.
#
#   libraries.sh <list> <lock>

set -eu

list="$1"
lock="$2"

# Sets the variable digest. The output of the program is read whole before it is cut, because a pipe
# reports only how its last program ended, and a digest that could not be taken would go unnoticed.
read_digest() {
    if command -v sha256sum >/dev/null 2>&1; then
        printed="$(sha256sum "$1")"
    else
        printed="$(shasum -a 256 "$1")"
    fi
    digest="${printed%% *}"
}

libraries="$(sed -nE 's/^ *([^ :]+:[^ :]+:[^ ]+):(compile|runtime):(\/.*\.jar).*$/\1 \3/p' "${list}")"
[ -n "${libraries}" ] || {
    printf '%s names no library\n' "${list}" >&2
    exit 1
}
mkdir -p "${lock%/*}"
while read -r coordinates file; do
    read_digest "${file}"
    printf '%s %s\n' "${digest}" "${coordinates}"
done > "${lock}.part" <<LIBRARIES
${libraries}
LIBRARIES
mv "${lock}.part" "${lock}"
