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
# line was last written. A tag moves, and a rebuild under a moved tag puts a different Java and
# operating-system foundation under a JAR verified against the ones this digest names. Tesseract is
# pinned separately below. The tag is kept beside the digest as the record of where the digest came
# from rather than as what is resolved, and the two are refreshed together:
#
#   docker buildx imagetools inspect eclipse-temurin:25-jdk --format '{{.Manifest.Digest}}'
ARG JAVA_IMAGE=eclipse-temurin:25-jdk@sha256:e787e08ef76f4c16866108cd7f9fcd96a68eef3ac6cc76866897d4d02d5a2262

# A Java 25 runtime and Java 25 JDK for custom rule compilation, Pandoc for DOCX conversion, the
# runtime libraries and English and Polish data Tesseract needs for optical character recognition,
# pdftotext for PDF text extraction, and the fonts the PDF backend renders with.
FROM ${JAVA_IMAGE} AS external-tools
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

# Ubuntu supplies the runtime libraries and trained data above, but its Tesseract engine trails the
# release whose OCR behavior this repository verifies. Build that engine from an immutable upstream
# archive and keep it under its own prefix, so the system package supplies dependencies without
# deciding which executable a run reaches. The archive checksum pins the source bytes rather than a
# tag that an upstream repository could move.
FROM external-tools AS tesseract-builder
ADD --checksum=sha256:9218e62793116d42a9f6d14cd9348518b27f382096eea3d0f2d1a24616bb5884 \
    https://github.com/tesseract-ocr/tesseract/archive/refs/tags/5.5.3.tar.gz \
    /tmp/tesseract.tar.gz
RUN set -eux; \
    apt-get update; \
    DEBIAN_FRONTEND=noninteractive apt-get install --yes --no-install-recommends \
        autoconf \
        automake \
        ca-certificates \
        g++ \
        libtool \
        libleptonica-dev \
        make \
        pkg-config; \
    tar --extract --gzip --file /tmp/tesseract.tar.gz --directory /tmp; \
    cd /tmp/tesseract-5.5.3; \
    ./autogen.sh; \
    ./configure --prefix=/opt/tesseract; \
    make --jobs=2; \
    make install; \
    rm --recursive \
        /opt/tesseract/include \
        /opt/tesseract/lib/libtesseract.a \
        /opt/tesseract/lib/libtesseract.la \
        /opt/tesseract/lib/pkgconfig

FROM external-tools AS runtime

COPY --from=tesseract-builder /opt/tesseract/ /opt/tesseract/

ENV PATH="/opt/tesseract/bin:${PATH}"

# Copy the distribution's trained data into the prefix the source build reads, then assert every
# byte and native-version boundary that can change recognition. A package repository may publish a
# replacement, but a changed engine, Leptonica library, or language model fails the image build
# instead of silently changing a lint verdict.
RUN set -eux; \
    cp --archive /usr/share/tesseract-ocr/5/tessdata/. /opt/tesseract/share/tessdata/; \
    test "$(tesseract --version 2>&1 | sed -n '1p')" = 'tesseract 5.5.3'; \
    test "$(tesseract --version 2>&1 | sed -n '2p')" = ' leptonica-1.86.0'; \
    printf '%s  %s\n' \
        '7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2' \
        '/opt/tesseract/share/tessdata/eng.traineddata' \
        'c4476cdbc0e33d898d32345122b7be1cbf85ace15f920f06c7714756e1ef79b2' \
        '/opt/tesseract/share/tessdata/pol.traineddata' \
        '9cf5d576fcc47564f11265841e5ca839001e7e6f38ff7f7aacf46d15a96b00ff' \
        '/opt/tesseract/share/tessdata/osd.traineddata' \
        | sha256sum --check --strict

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
