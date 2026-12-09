# The adocent runtime image.
#
# The image carries every tool the adocent JAR calls, so a container command reaches the same
# toolchain on every host. Build it from the repository root:
#
#   mvn clean package
#   docker build --tag ghcr.io/ciechanowiec/adocent:local .
#
# The JAR carries every Java library a run reaches and the recognition models, and the host builds it
# rather than a stage of this build, because a container on a network that intercepts TLS cannot reach
# Maven Central while the host running the build already can. The image copies that one JAR, so it
# runs the same libraries and the one copy of the models the tests read with, and adds what lies
# outside Java: the tools a DOCX conversion finishes with. The libraries the JAR carries whole are
# unpacked beside it, where its class path names them, as the installer unpacks them on a host.
#
# That is the build ./install.sh performs, and the tag is how the build is reached rather than what
# the JAR it installs names. The installer asks docker image inspect for the image ID the tag points
# at and pins the JAR to sha256:<image ID>, which the local image store resolves and no registry is
# asked about. That is what makes a source checkout runnable before any release.
#
# A release names the image the other way, because the digest of the image index that a push reports
# is the only digest a registry resolves ghcr.io/ciechanowiec/adocent@sha256:<digest> against:
#
#   docker buildx build --platform linux/amd64,linux/arm64 --push \
#       --metadata-file target/image-push.json --tag ghcr.io/ciechanowiec/adocent:<version> .
#   IMAGE=ghcr.io/ciechanowiec/adocent@$(jq -r '."containerimage.digest"' target/image-push.json)
#   mvn clean package -Dadocent.runtime.image="${IMAGE}"
#
# Asking docker image inspect --format '{{.Id}}' instead answers with the digest of an image
# configuration, which under a multi-platform push is neither of the two configurations nor the index
# that names them, so it resolves for nobody but the host that built it. That is the whole of what
# the local form is for, and the whole of why a release cannot use it. A build that does not push
# produces no index at all, which is why .github/workflows/release.yml pins the JAR and this file
# cannot.
#
# The Maven build never builds this image. Nothing adocent contributes to its own verification may
# require a running Docker daemon.

# The base image is pinned by the digest of the index the eclipse-temurin:25-jdk tag named when this
# line was last written. A tag moves, and a rebuild under a moved tag puts a different Java and
# operating-system foundation under a JAR verified against the ones this digest names. The
# recognition models and the conversion tools are pinned separately below. The tag is kept beside the digest as the record of where the digest came
# from rather than as what is resolved, and the two are refreshed together:
#
#   docker buildx imagetools inspect eclipse-temurin:25-jdk --format '{{.Manifest.Digest}}'
ARG JAVA_IMAGE=eclipse-temurin:25-jdk@sha256:e787e08ef76f4c16866108cd7f9fcd96a68eef3ac6cc76866897d4d02d5a2262

# A Java 25 runtime and the JDK jar tool that lists archive entries below, and Pandoc for DOCX
# conversion. A PDF export needs no tool and no font here: the PDF backend sets type only in the fonts
# the JAR carries, and the lossless recompression that finishes the export and the reading of an
# archived PDF are done by a Java library carried in the JAR, as the recognition models are run by
# another.
#
# Each package is pinned to the version the distribution of the base image supplies, so a rebuild puts
# the same tools under the JAR. A version the distribution has since replaced fails the build rather
# than installing another; refresh the pins together with the base image:
#
#   apt-cache policy pandoc git zip
FROM ${JAVA_IMAGE} AS external-tools
RUN set -eux; \
    apt-get update; \
    DEBIAN_FRONTEND=noninteractive apt-get install --yes --no-install-recommends \
        pandoc=3.7.0.2+ds-1 \
        git=1:2.53.0-1ubuntu1.2 \
        zip=3.0-15ubuntu3.1; \
    rm -rf /var/lib/apt/lists/*

FROM external-tools AS runtime
# A step that pipes one command into another fails when any of them fails, not only the last one.
SHELL ["/bin/bash", "-o", "pipefail", "-c"]

# The JAR with every library and model a run reaches: AsciidoctorJ with the PDF backend, the
# LanguageTool engine with the English and Polish models, PDFBox with the JBIG2 decoder it renders
# scans with, the WebAssembly runtime that runs the JPEG 2000 decoder, the ONNX Runtime that executes
# the recognition models, and the WEBP decoder.
COPY target/adocent.jar /opt/adocent/adocent.jar

# The ONNX Runtime carries a native library for every platform it is published for, and a Linux
# container reaches only the two Linux ones. The macOS and Windows libraries, with the debug symbols
# the macOS one travels with, are a large part of the JAR, so they are taken out here. The two Linux
# libraries are asserted to remain, so a moved archive layout fails the build rather than leaving a
# runtime with no library to load.
RUN set -eux; \
    zip --delete /opt/adocent/adocent.jar \
        'ai/onnxruntime/native/osx-aarch64/*' \
        'ai/onnxruntime/native/win-x64/*'; \
    jar --list --file /opt/adocent/adocent.jar > /tmp/natives.txt; \
    grep -qx 'ai/onnxruntime/native/linux-x64/libonnxruntime.so' /tmp/natives.txt; \
    grep -qx 'ai/onnxruntime/native/linux-aarch64/libonnxruntime.so' /tmp/natives.txt; \
    rm /tmp/natives.txt

# The JAR inside the image carries no reference to the image. That absence is what tells this copy of
# adocent it is already inside the container and has no container left to start, so it is stripped
# here rather than left to whoever built the JAR that was copied in.
RUN set -eux; \
    zip --delete /opt/adocent/adocent.jar container/runtime-image.txt; \
    jar --list --file /opt/adocent/adocent.jar > /tmp/entries.txt; \
    if grep -qx 'container/runtime-image.txt' /tmp/entries.txt; then exit 1; fi; \
    grep -qx 'eu/ciechanowiec/adocent/cli/Adocent.class' /tmp/entries.txt; \
    rm /tmp/entries.txt

# The libraries offered only under the GNU Lesser General Public License travel in the JAR whole,
# under adocent-lib/, and its manifest names them on the class path relative to the JAR. They are
# unpacked beside it, where the class loader of the application reads them and the startup cache below
# holds their classes, and taken out of the JAR, which the image would otherwise carry them in twice.
# The training lint below reaches the grammar engine, so a library the JAR names and does not carry
# fails the build there rather than the first run that reaches for it.
WORKDIR /opt/adocent
RUN set -eux; \
    jar --extract --file adocent.jar adocent-lib/; \
    zip --delete adocent.jar 'adocent-lib/*'; \
    test -s adocent-lib/languagetool-core.jar

# Every run starts a fresh virtual machine, and most of a short run goes to loading and linking the
# classes of the parser, the grammar engine and the rules. A training run here lints the writing
# guideline the image carries with the flags the start script gives a lint, and the virtual machine keeps
# those classes loaded and linked in an ahead-of-time cache that every later run starts from. A run
# measured shorter by about a third of a second, on a one-paragraph document and on a long one alike.
# The cache records the JAR it was trained on, which is why it is made only after the JAR is final. The guideline yields findings outside this repository, so a lint that reports them
# is a training run that worked, and only a run that failed stops the build. The training project is
# set up by init itself, which creates the repository and commits to it. The image configures no Git
# identity, and init refuses to commit under one Git would only guess, so the run is given one.
WORKDIR /tmp/training
RUN set -euf; \
    java="java -XX:InitialRAMPercentage=12.5 -XX:TieredStopAtLevel=1 -Djava.io.tmpdir=/tmp -Duser.home=/tmp \
        --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow \
        -cp /opt/adocent/adocent.jar"; \
    GIT_AUTHOR_NAME=adocent GIT_AUTHOR_EMAIL=adocent@localhost \
        GIT_COMMITTER_NAME=adocent GIT_COMMITTER_EMAIL=adocent@localhost \
        $java eu.ciechanowiec.adocent.cli.Adocent init > /dev/null; \
    status=0; \
    $java -XX:AOTCacheOutput=/opt/adocent/adocent.aot eu.ciechanowiec.adocent.cli.Adocent \
        lint README-guideline-writing.adoc --json > /dev/null 2>&1 || status=$?; \
    test "${status}" -le 1; \
    test -s /opt/adocent/adocent.aot; \
    set +f; \
    rm -rf /tmp/* /tmp/.[!.]*

# The container runs under the numeric identity owning the project repository root on a host system
# that shares its kernel with it, and under the identity below on every other one. Neither names an
# account inside the image, so neither has a home directory of its own. This points the home
# directory at a path every identity may write.
ENV HOME=/tmp

# The project repository is mounted here, and this is where a container command starts.
WORKDIR /workspace

# Nothing a container command does asks for the privileges of the root account: it reads a project,
# runs the tools the image carries over it, and writes what it produced beside the document. A host
# that maps repository ownership passes an identity of its own and overrides this one, so this is
# what a run is left with wherever nothing else settles the question.
USER 65534:65534

# A container command starts adocent through the script below, which states the flags of the virtual
# machine and why each is set, and which chooses the compiler tier by the command it is given.
COPY src/main/docker/start.sh /opt/adocent/start.sh
ENTRYPOINT ["/bin/sh", "/opt/adocent/start.sh"]
