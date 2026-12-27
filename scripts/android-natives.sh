#!/usr/bin/env bash
# Builds the real Skylight engine as a shared library for each Android ABI.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
ndk="${ANDROID_NDK_HOME:-}"
if [[ -z "$ndk" ]]; then
  ndk="$(ls -d "$sdk"/ndk/* 2>/dev/null | sort | tail -1 || true)"
fi
if [[ -z "$ndk" || ! -d "$ndk" ]]; then
  echo "Android NDK not found. Set ANDROID_HOME or ANDROID_NDK_HOME." >&2
  exit 1
fi
host="linux-x86_64"
prebuilt="$ndk/toolchains/llvm/prebuilt/$host/bin"
out="$root/android/app/src/main/jniLibs"
api=26

build_one() {
  local abi="$1" target="$2" clang="$3"
  local linker="$prebuilt/${clang}${api}-clang"
  export "CARGO_TARGET_$(echo "$target" | tr 'a-z-' 'A-Z_')_LINKER=$linker"
  export "CC_${target//-/_}=$linker"
  export "CXX_${target//-/_}=${linker}++"
  export "AR_${target//-/_}=$prebuilt/llvm-ar"
  export AR="$prebuilt/llvm-ar"
  if command -v rustup >/dev/null 2>&1; then
    rustup run stable cargo build -p skylight --release --target "$target" --locked
  else
    cargo build -p skylight --release --target "$target" --locked
  fi
  mkdir -p "$out/$abi"
  cp "$root/target/$target/release/libskylight.so" "$out/$abi/libskylight_android.so"
}

build_one arm64-v8a aarch64-linux-android aarch64-linux-android
build_one armeabi-v7a armv7-linux-androideabi armv7a-linux-androideabi
build_one x86_64 x86_64-linux-android x86_64-linux-android
echo "Native libraries are in $out"
