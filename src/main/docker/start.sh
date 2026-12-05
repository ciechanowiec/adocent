#!/bin/sh
# Starts adocent inside the runtime image with the arguments a container command was given.
#
# The temporary and home directories are set here rather than through JAVA_TOOL_OPTIONS, because that
# variable makes every JVM start announce itself on standard error and a run reports only its own
# diagnostics there.
#
# The two access flags below keep that same promise for the libraries the image carries. The AsciiDoc
# parser is reached through JRuby, which reads memory through sun.misc.Unsafe and loads a native stub
# through JFFI, and the ONNX Runtime loads its own native library. A Java 25 runtime announces both on
# standard error unless the access is granted, and an announcement about a library is not a
# diagnostic of the run.
#
# The ONNX Runtime unpacks its native library into the temporary directory when it is first loaded,
# which is why that directory has to be one every identity may write.
#
# The heap starts at an eighth of the memory the container sees rather than at the sixty-fourth the
# runtime starts with on its own, because a run reads every picture it recognizes into memory at
# once and a heap that grows into that a step at a time collects garbage at every step. The ceiling
# the runtime sets on its own, a quarter, is left where it is.
#
# The cache the image trains is read by every run. A virtual machine that finds the cache unusable,
# which a changed flag or library would cause, warns about it on standard output, where a run writes
# its JSON report, so those warnings are turned off and such a run simply starts the way it would have
# started without the cache.
#
# The just-in-time compiler stops at its first tier for a run that lasts seconds. A profile of a lint
# showed the second tier spending about as much processor time compiling the code of the parser, the
# grammar engine and the rules as the run spent executing it, on the same processors the run was
# executing on. Code compiled by the first tier runs a little slower and is ready far sooner, and a
# lint of either length measured shorter under it, a one-paragraph document by about a third and a
# long report by about a tenth, with the findings the same. An HTML or DOCX conversion of the manual
# measured a few percent shorter under it as well.
#
# Two runs last long enough for the second tier to pay for itself: the PDF conversion, which sets
# every line of the document through JRuby on one thread, and the preview worker, which renders and
# lints the same document again on every saved change for as long as it is watched. The PDF of the
# manual took about a fifth less time with both tiers, so those two runs keep them. The cache still
# loads under either choice.
set -eu

tier='-XX:TieredStopAtLevel=1'
case "${1-}" in
    watch)
        tier=''
        ;;
    convert)
        previous=''
        for argument in "$@"; do
            if [ "${previous}" = '--to' ] && [ "${argument}" = 'pdf' ]; then
                tier=''
            fi
            previous="${argument}"
        done
        ;;
    *)
        ;;
esac

# Version control is asked about the mounted repository, and it refuses to answer about a working tree
# owned by an identity other than the one asking. The container runs under an identity the image knows
# nothing about, over a mount presenting whatever ownership the host translates it to, so the two agree
# on no host in particular. An unanswered question is read as a project under no version control at
# all, which would quietly change what the rules about pinning report, so every working tree this
# container is handed is declared one Git may answer about. A run tells Git to read no configuration of
# the machine or of an account, so the declaration is handed over as the configuration Git is started
# with, which is the one place a run leaves to the image. A container reaches no network and sees
# nothing but the one repository it was started for.
export GIT_CONFIG_PARAMETERS="'safe.directory=*'"

exec java \
    -XX:AOTCache=/opt/adocent/adocent.aot \
    '-Xlog:aot*=off' \
    '-Xlog:cds*=off' \
    -XX:InitialRAMPercentage=12.5 \
    ${tier:+"${tier}"} \
    -Djava.io.tmpdir=/tmp \
    -Duser.home=/tmp \
    --enable-native-access=ALL-UNNAMED \
    --sun-misc-unsafe-memory-access=allow \
    -cp '/opt/adocent/adocent.jar:/opt/adocent/lib/*' \
    eu.ciechanowiec.adocent.cli.Adocent "$@"
