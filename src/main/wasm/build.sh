#!/bin/sh
# Builds src/main/resources/wasm/openjpeg.wasm, the JPEG 2000 decoder adocent runs as WebAssembly.
#
# The decoder is OpenJPEG compiled together with jpeg2000.c, which hands one picture held in memory to
# OpenJPEG and answers its samples. Run as WebAssembly, the decoder needs no native library on any host,
# and a picture that drives it wrong reaches nothing outside the memory the module was given.
#
# The Maven build never runs this script, because nothing adocent contributes to its own verification
# may require a running Docker daemon. The module it writes is committed instead, and the digest it
# prints is the one OpenJpegModule verifies the module against, so a rebuild that changes a single byte
# fails the tests until that digest is updated together with the module. Every input is pinned: the
# compiler by the digest of its image, and the OpenJPEG release by the digest of its source archive.
# Compiled from the same inputs, the module comes out byte for byte the same.
#
# The memory the module may grow to is capped at one gibibyte. A picture that needs more is answered as
# one that would not fit, rather than taking the memory of the process with it.
#
# Run from anywhere, with Docker running:
#
#   src/main/wasm/build.sh
set -eu

OPENJPEG_VERSION=2.5.4
OPENJPEG_SHA256=a695fbe19c0165f295a8531b1e4e855cd94d0875d2f88ec4b61080677e27188a
# wasi-sdk 25.0: wasi-libc 574b88da4815, LLVM 19.1.5.
WASI_SDK=ghcr.io/webassembly/wasi-sdk@sha256:fdebde86990902087ecc470bf993ffec4d646e8fbd2e68c290a44120437622d0

repository=$(cd "$(dirname "$0")/../../.." && pwd)
work="${repository}/target/wasm-build"
rm -rf "${work}"
mkdir -p "${work}"

archive="${work}/openjpeg-${OPENJPEG_VERSION}.tar.gz"
curl --proto '=https' --tlsv1.2 -fsSL -o "${archive}" \
    "https://github.com/uclouvain/openjpeg/archive/refs/tags/v${OPENJPEG_VERSION}.tar.gz"
printf '%s  %s\n' "${OPENJPEG_SHA256}" "${archive}" | shasum -a 256 -c - >/dev/null
tar -xzf "${archive}" -C "${work}"

docker run --rm --network none \
    -v "${work}:/work" -v "${repository}/src/main/wasm:/wasm:ro" \
    -e "OPENJPEG_VERSION=${OPENJPEG_VERSION}" "${WASI_SDK}" /bin/sh -eu -c '
        sdk=/opt/wasi-sdk
        clocks=-D_WASI_EMULATED_PROCESS_CLOCKS
        cmake -S "/work/openjpeg-${OPENJPEG_VERSION}" -B /work/build -G Ninja \
            -DCMAKE_TOOLCHAIN_FILE="${sdk}/share/cmake/wasi-sdk.cmake" -DWASI_SDK_PREFIX="${sdk}" \
            -DCMAKE_BUILD_TYPE=Release -DCMAKE_C_FLAGS="${clocks}" -DBUILD_SHARED_LIBS=OFF \
            -DBUILD_STATIC_LIBS=ON -DBUILD_CODEC=OFF -DBUILD_TESTING=OFF -DBUILD_THIRDPARTY=OFF \
            -DOPJ_USE_THREAD=OFF -DBUILD_JPIP=OFF >/work/cmake.log
        cmake --build /work/build --target openjp2 >/work/build.log
        "${sdk}/bin/clang" --target=wasm32-wasip1 -O2 -mexec-model=reactor "${clocks}" \
            -I "/work/openjpeg-${OPENJPEG_VERSION}/src/lib/openjp2" -I /work/build/src/lib/openjp2 \
            /wasm/jpeg2000.c /work/build/bin/libopenjp2.a -lwasi-emulated-process-clocks \
            -Wl,--export=jpeg2000_decode -Wl,--export=malloc -Wl,--export=free \
            -Wl,--max-memory=1073741824 -Wl,--strip-all -o /work/openjpeg.wasm
    '

mkdir -p "${repository}/src/main/resources/wasm"
cp "${work}/openjpeg.wasm" "${repository}/src/main/resources/wasm/openjpeg.wasm"
chmod 644 "${repository}/src/main/resources/wasm/openjpeg.wasm"
shasum -a 256 "${repository}/src/main/resources/wasm/openjpeg.wasm"
