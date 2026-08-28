# The adocent runtime image.
#
# The image carries every tool the adocent JAR calls, so a container command reaches the same
# toolchain on every host. Build it from the repository root:
#
#   mvn clean package
#   mvn -Pimage dependency:copy-dependencies
#   docker build --tag ghcr.io/ciechanowiec/adocent:local .
#
# The Java libraries are resolved by the host rather than by a stage of this build, because a
# container on a network that intercepts TLS cannot reach Maven Central while the host running the
# build already can. Resolving them on the host also leaves this build with no network of its own
# beyond the base image it starts from.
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
# line was last written. A tag moves, and a rebuild under a moved tag puts a different Java, Pandoc
# and Tesseract under a JAR that was verified against the ones this digest names. The tag is kept
# beside the digest as the record of where the digest came from rather than as what is resolved, and
# the two are refreshed together:
#
#   docker buildx imagetools inspect eclipse-temurin:25-jdk --format '{{.Manifest.Digest}}'
ARG JAVA_IMAGE=eclipse-temurin:25-jdk@sha256:e787e08ef76f4c16866108cd7f9fcd96a68eef3ac6cc76866897d4d02d5a2262

# A Java 25 runtime and Java 25 JDK for custom rule compilation, Pandoc for DOCX conversion,
# Tesseract with English and Polish data for optical character recognition, pdftotext for PDF text
# extraction, and the fonts the PDF backend renders with.
FROM ${JAVA_IMAGE} AS runtime
RUN set -eux; \
    apt-get update; \
    DEBIAN_FRONTEND=noninteractive apt-get install --yes --no-install-recommends \
        pandoc \
        tesseract-ocr \
        tesseract-ocr-eng \
        tesseract-ocr-pol \
        poppler-utils \
        git \
        fonts-dejavu \
        fonts-liberation2 \
        fonts-noto-core \
        fonts-noto-color-emoji \
        zip; \
    rm -rf /var/lib/apt/lists/*

# Version control is asked about the mounted repository, and it refuses to answer about a working
# tree owned by an identity other than the one asking. The container runs under an identity the image
# knows nothing about, over a mount presenting whatever ownership the host translates it to, so the
# two agree on no host in particular. An unanswered question is read as a project under no version
# control at all, which would quietly change what the rules about pinning report, so every working
# tree this image is handed is declared one it may answer about. A container reaches no network and
# sees nothing but the one repository it was started for.
RUN git config --system --add safe.directory '*'

# AsciidoctorJ with the PDF backend, and the LanguageTool engine with the English and Polish models,
# as the host resolved them.
COPY target/image-lib /opt/adocent/lib
COPY target/adocent.jar /opt/adocent/adocent.jar

# The JAR inside the image carries no reference to the image. That absence is what tells this copy of
# adocent it is already inside the container and has no container left to start, so it is stripped
# here rather than left to whoever built the JAR that was copied in.
RUN set -eux; \
    zip --delete /opt/adocent/adocent.jar container/runtime-image.txt; \
    jar --list --file /opt/adocent/adocent.jar > /tmp/entries.txt; \
    ! grep -qx 'container/runtime-image.txt' /tmp/entries.txt; \
    grep -qx 'eu/ciechanowiec/adocent/cli/Adocent.class' /tmp/entries.txt; \
    rm /tmp/entries.txt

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
# through JFFI. A Java 25 runtime announces both on standard error unless the access is granted, and
# an announcement about a library is not a diagnostic of the run.
ENTRYPOINT ["java", \
    "-Djava.io.tmpdir=/tmp", \
    "-Duser.home=/tmp", \
    "--enable-native-access=ALL-UNNAMED", \
    "--sun-misc-unsafe-memory-access=allow", \
    "-cp", "/opt/adocent/adocent.jar:/opt/adocent/lib/*", \
    "eu.ciechanowiec.adocent.cli.Adocent"]
