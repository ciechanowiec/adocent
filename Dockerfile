# The adocent runtime image.
#
# The image carries every tool the adocent JAR calls, so a container command reaches the same
# toolchain on every host. It is built from the repository root after `mvn clean package`, because the
# JAR it places at /opt/adocent/adocent.jar is the one that build produced:
#
#   mvn clean package
#   docker build --tag ghcr.io/ciechanowiec/adocent:local .
#
# The Maven build never builds this image. Nothing adocent contributes to its own verification may
# require a running Docker daemon.
#
# syntax=docker/dockerfile:1

ARG JAVA_IMAGE=eclipse-temurin:25-jdk
ARG MAVEN_IMAGE=maven:3.9-eclipse-temurin-25

# The versions the image pins. The LanguageTool version is the one the adocent JAR declares, because
# the JAR loads the engine from this image rather than carrying it.
ARG ASCIIDOCTORJ_VERSION=3.0.0
ARG ASCIIDOCTORJ_PDF_VERSION=2.3.19
ARG LANGUAGETOOL_VERSION=6.6

# Resolves the Java libraries the image supplies to the adocent JAR: AsciidoctorJ with the PDF
# backend, and the LanguageTool engine with the English and Polish models. Resolution happens in a
# stage of its own so that neither Maven nor its local repository reaches the finished image.
FROM ${MAVEN_IMAGE} AS libraries
ARG ASCIIDOCTORJ_VERSION
ARG ASCIIDOCTORJ_PDF_VERSION
ARG LANGUAGETOOL_VERSION
ENV MAVEN_REPOSITORY=/root/.m2/repository
RUN set -eux; \
    for artifact in \
        "org.asciidoctor:asciidoctorj:${ASCIIDOCTORJ_VERSION}" \
        "org.asciidoctor:asciidoctorj-pdf:${ASCIIDOCTORJ_PDF_VERSION}" \
        "org.languagetool:languagetool-core:${LANGUAGETOOL_VERSION}" \
        "org.languagetool:language-en:${LANGUAGETOOL_VERSION}" \
        "org.languagetool:language-pl:${LANGUAGETOOL_VERSION}"; \
    do \
        mvn --batch-mode --no-transfer-progress \
            org.apache.maven.plugins:maven-dependency-plugin:3.8.1:get \
            -Dartifact="${artifact}"; \
    done; \
    mkdir -p /opt/adocent/lib; \
    find "${MAVEN_REPOSITORY}" -type f -name '*.jar' \
        ! -name '*-sources.jar' ! -name '*-javadoc.jar' \
        -exec cp -n '{}' /opt/adocent/lib/ ';'

# The image itself: a Java 25 runtime and Java 25 JDK for custom rule compilation, Pandoc for DOCX
# conversion, Tesseract with English and Polish data for optical character recognition, pdftotext for
# PDF text extraction, and the fonts the PDF backend renders with.
FROM ${JAVA_IMAGE} AS runtime
RUN set -eux; \
    apt-get update; \
    DEBIAN_FRONTEND=noninteractive apt-get install --yes --no-install-recommends \
        pandoc \
        tesseract-ocr \
        tesseract-ocr-eng \
        tesseract-ocr-pol \
        poppler-utils \
        fonts-dejavu \
        fonts-liberation2 \
        fonts-noto-core \
        fonts-noto-color-emoji; \
    rm -rf /var/lib/apt/lists/*

COPY --from=libraries /opt/adocent/lib /opt/adocent/lib
COPY target/adocent.jar /opt/adocent/adocent.jar

# The container runs under the numeric identity owning the project repository root, which names no
# account inside the image and so has no home directory of its own. Both variables below therefore
# point at paths every identity may write.
ENV HOME=/tmp
ENV JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=/tmp -Duser.home=/tmp"

# The project repository is mounted here, and this is where a container command starts.
WORKDIR /workspace

ENTRYPOINT ["java", "-cp", "/opt/adocent/adocent.jar:/opt/adocent/lib/*", "eu.ciechanowiec.adocent.cli.Adocent"]
