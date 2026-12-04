FROM ubuntu:24.04

ENV DEBIAN_FRONTEND=noninteractive

RUN apt-get update && apt-get install -y --no-install-recommends \
    openjdk-21-jdk maven gcc make bison flex pkg-config libssl-dev libicu-dev \
    curl ca-certificates python3 tar gzip bzip2 xz-utils perl file binutils \
    libgtk-3-0t64 libxtst6 libxrender1 libxi6 libx11-6 libasound2t64 \
    util-linux coreutils findutils sed grep gawk \
    && rm -rf /var/lib/apt/lists/*

ENV JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64

WORKDIR /src

ENTRYPOINT ["bash", "distribution/linux/packaging/build-portable.sh"]
