# The adocent runtime image.
#
# The image carries every tool the adocent JAR calls, so a container command reaches the same
# toolchain on every host. Build it from the repository root:
#
#   mvn clean package
#   mvn -Pimage dependency:copy-dependencies
#   docker build --tag ghcr.io/ciechanowiec/adocent:local .
#
# The Java libraries and the recognition models are resolved by the host rather than by a stage of
# this build, because a container on a network that intercepts TLS cannot reach Maven Central or the
# model repository while the host running the build already can. Resolving them on the host also
# leaves this build with no network of its own beyond the base image it starts from, and it puts the
# one copy of the models that the tests read with into the image.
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
# recognition models and the PDF tools are pinned separately below. The tag is kept beside the digest as the record of where the digest came
# from rather than as what is resolved, and the two are refreshed together:
#
#   docker buildx imagetools inspect eclipse-temurin:25-jdk --format '{{.Manifest.Digest}}'
ARG JAVA_IMAGE=eclipse-temurin:25-jdk@sha256:e787e08ef76f4c16866108cd7f9fcd96a68eef3ac6cc76866897d4d02d5a2262

# A Java 25 runtime and the JDK jar tool that lists archive entries below, Pandoc for DOCX conversion,
# pdftotext for PDF text extraction and pdftoppm for rendering the pages of a PDF without a text
# layer, and the fonts the PDF backend renders with. Optical character recognition needs no tool
# here: the recognition models are run by a Java library the image carries beside the others.
#
# Each package is pinned to the version the distribution of the base image supplies, so a rebuild puts
# the same tools under the JAR. A version the distribution has since replaced fails the build rather
# than installing another; refresh the pins together with the base image:
#
#   apt-cache policy pandoc poppler-utils git fonts-dejavu fonts-liberation2 fonts-noto-core \
#       fonts-noto-color-emoji zip
FROM ${JAVA_IMAGE} AS external-tools
RUN set -eux; \
    apt-get update; \
    DEBIAN_FRONTEND=noninteractive apt-get install --yes --no-install-recommends \
        pandoc=3.7.0.2+ds-1 \
        poppler-utils=26.01.0-2ubuntu0.3 \
        git=1:2.53.0-1ubuntu1.1 \
        fonts-dejavu=2.37-8build1 \
        fonts-liberation2=1:2.1.5-3build1 \
        fonts-noto-core=20201225-2build1 \
        fonts-noto-color-emoji=2.051-1build1 \
        zip=3.0-15ubuntu3; \
    rm -rf /var/lib/apt/lists/*

# The PDF tools come from the distribution, which is the one place a version of them is not chosen
# here, so the version the distribution supplies is asserted instead. A base image whose poppler
# moved fails the build rather than rendering pages differently under a JAR proven against this one.
FROM external-tools AS runtime
# A step that pipes one command into another fails when any of them fails, not only the last one.
SHELL ["/bin/bash", "-o", "pipefail", "-c"]
RUN set -eux; \
    test "$(pdftoppm -v 2>&1 | sed -n '1p')" = 'pdftoppm version 26.01.0'

# Copy only the verified OCR inputs, so unrelated or stale model files cannot enter the image.
COPY target/models/PP-OCRv6_det_small.onnx target/models/PP-OCRv6_rec_small.onnx /opt/adocent/models/
RUN set -eux; \
    printf '%s  %s\n' \
        '090f04abcd9d9a7498bc4ebf677e4cb9bdce1fe4197ddb7e529f1ef44e1ff94f' \
        '/opt/adocent/models/PP-OCRv6_det_small.onnx' \
        '6f327246b50388f3c176ae304bd95767ea6dc0c9ae92153ef8cbe210b3c14884' \
        '/opt/adocent/models/PP-OCRv6_rec_small.onnx' \
        | sha256sum --check --strict

# Version control is asked about the mounted repository, and it refuses to answer about a working
# tree owned by an identity other than the one asking. The container runs under an identity the image
# knows nothing about, over a mount presenting whatever ownership the host translates it to, so the
# two agree on no host in particular. An unanswered question is read as a project under no version
# control at all, which would quietly change what the rules about pinning report, so every working
# tree this image is handed is declared one it may answer about. A container reaches no network and
# sees nothing but the one repository it was started for.
RUN git config --system --add safe.directory '*'

# AsciidoctorJ with the PDF backend, the LanguageTool engine with the English and Polish models, the
# ONNX Runtime that executes the recognition models, and the WEBP decoder, as the host resolved them.
COPY target/image-lib /opt/adocent/lib
COPY target/adocent.jar /opt/adocent/adocent.jar

# The ONNX Runtime archive carries a native library for every platform it is published for, and a
# Linux container reaches only the two Linux ones. The macOS and Windows libraries, with the debug
# symbols the macOS one travels with, are more than half of the archive, so they are taken out here.
# The two Linux libraries are asserted to remain, so a moved archive layout fails the build rather
# than leaving a runtime with no library to load.
RUN set -eux; \
    zip --delete /opt/adocent/lib/onnxruntime-1.29.0.jar \
        'ai/onnxruntime/native/osx-aarch64/*' \
        'ai/onnxruntime/native/win-x64/*'; \
    jar --list --file /opt/adocent/lib/onnxruntime-1.29.0.jar > /tmp/natives.txt; \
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

# Every run starts a fresh virtual machine, and most of a short run goes to loading and linking the
# classes of the parser, the grammar engine and the rules. A training run here lints the writing
# guideline the image carries with the flags of the entry point below, and the virtual machine keeps
# those classes loaded and linked in an ahead-of-time cache that every later run starts from. A run
# measured shorter by about a third of a second, on a one-paragraph document and on a long one alike.
# The cache records the libraries and the JAR it was trained on, which is why it is made only after
# both are final. The guideline yields findings outside this repository, so a lint that reports them
# is a training run that worked, and only a run that failed stops the build. The training project is
# set up by init itself, which creates the repository and commits to it. The image configures no Git
# identity, and init refuses to commit under one Git would only guess, so the run is given one.
WORKDIR /tmp/training
RUN set -euf; \
    java="java -XX:InitialRAMPercentage=12.5 -XX:TieredStopAtLevel=1 -Djava.io.tmpdir=/tmp -Duser.home=/tmp \
        -Dadocent.models=/opt/adocent/models --enable-native-access=ALL-UNNAMED \
        --sun-misc-unsafe-memory-access=allow -cp /opt/adocent/adocent.jar:/opt/adocent/lib/*"; \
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
# The models property names the directory copied above to the JAR, the way the build names
# target/models to the tests, so nothing but the image decides which models a run reads with. The
# ONNX Runtime unpacks its native library into the temporary directory when it is first loaded, which
# is why that directory has to be one every identity may write.
#
# The heap starts at an eighth of the memory the container sees rather than at the sixty-fourth the
# runtime starts with on its own, because a run reads every picture it recognizes into memory at
# once and a heap that grows into that a step at a time collects garbage at every step. The ceiling
# the runtime sets on its own, a quarter, is left where it is.
#
# The cache made above is read by every run. A virtual machine that finds the cache unusable, which
# a changed flag or library would cause, warns about it on standard output, where a run writes its
# JSON report, so those warnings are turned off and such a run simply starts the way it would have
# started without the cache.
#
# The just-in-time compiler stops at its first tier. A run lasts seconds, and a profile of one showed
# the second tier spending about as much processor time compiling the code of the parser, the grammar
# engine and the rules as the run spent executing it, on the same processors the run was executing
# on. Code compiled by the first tier runs a little slower and is ready far sooner, and a run of
# either length measured shorter under it, a one-paragraph document by about a third and a long
# report by about a tenth, with the findings the same.
ENTRYPOINT ["java", \
    "-XX:AOTCache=/opt/adocent/adocent.aot", \
    "-Xlog:aot*=off", \
    "-Xlog:cds*=off", \
    "-XX:InitialRAMPercentage=12.5", \
    "-XX:TieredStopAtLevel=1", \
    "-Djava.io.tmpdir=/tmp", \
    "-Duser.home=/tmp", \
    "-Dadocent.models=/opt/adocent/models", \
    "--enable-native-access=ALL-UNNAMED", \
    "--sun-misc-unsafe-memory-access=allow", \
    "-cp", "/opt/adocent/adocent.jar:/opt/adocent/lib/*", \
    "eu.ciechanowiec.adocent.cli.Adocent"]
