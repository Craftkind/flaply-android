#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
NDK_DIR="${ANDROID_NDK_HOME:-$(ls -d "$SDK_DIR/ndk/"* 2>/dev/null | sort -V | tail -n 1)}"
NDK_BIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin"

if [ ! -d "$NDK_BIN" ]; then
  echo "Android NDK toolchain not found at $NDK_BIN" >&2
  exit 1
fi

export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$NDK_BIN/aarch64-linux-android24-clang"
export CC_aarch64_linux_android="$NDK_BIN/aarch64-linux-android24-clang"
export AR_aarch64_linux_android="$NDK_BIN/llvm-ar"

export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER="$NDK_BIN/armv7a-linux-androideabi24-clang"
export CC_armv7_linux_androideabi="$NDK_BIN/armv7a-linux-androideabi24-clang"
export AR_armv7_linux_androideabi="$NDK_BIN/llvm-ar"

cargo build --manifest-path "$ROOT_DIR/rust/Cargo.toml" --release \
  --target aarch64-linux-android \
  --target armv7-linux-androideabi

mkdir -p "$ROOT_DIR/app/src/main/jniLibs/arm64-v8a" "$ROOT_DIR/app/src/main/jniLibs/armeabi-v7a"
cp "$ROOT_DIR/rust/target/aarch64-linux-android/release/libflaply_core.so" \
   "$ROOT_DIR/app/src/main/jniLibs/arm64-v8a/libflaply_core.so"
cp "$ROOT_DIR/rust/target/armv7-linux-androideabi/release/libflaply_core.so" \
   "$ROOT_DIR/app/src/main/jniLibs/armeabi-v7a/libflaply_core.so"

ls -lh "$ROOT_DIR/app/src/main/jniLibs/"*/libflaply_core.so
