#!/usr/bin/env bash
# Rebuild the Android host against the same Rust runtime as the TV release.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
cache="$root/target/car-input"
tag=v0.2.4-beta.1
apk="Zap-$tag-android-tv.apk"
nsh_rev=$(cat "$root/nsh.rev")
archive="nsh-pinned.tar.gz"
mkdir -p "$cache"
cd "$cache"
if [[ ! -f "$apk" ]]; then
    curl -fL --retry 2 "https://github.com/joeseesun/zap/releases/download/$tag/$apk" -o "$apk.partial"
    mv "$apk.partial" "$apk"
fi
if [[ ! -f "$archive" ]]; then
    curl -fL --retry 2 "https://codeload.github.com/longbridge/nsh/tar.gz/$nsh_rev" -o "$archive.partial"
    mv "$archive.partial" "$archive"
fi
shasum -a 256 -c <<SUMS
8d426945f854c98a41d5fab630717411c04ddd763daf1e4cb629008e2ebb119c  $apk
b69a2a28c213bdaf12946b002c0247dc73d4c217cf8a483ee85072dfb8183c1f  $archive
SUMS
mkdir -p runtime nsh-java
unzip -qo "$apk" 'lib/*/libnsh.so' 'assets/nsh/*' 'assets/notices/*' -d runtime
tar -xzf "$archive" --strip-components 4 -C nsh-java "nsh-$nsh_rev/crates/nsh-platform-android/java"
cd "$root/hosts/android"
exec ./gradlew "-Pnsh.java=$cache/nsh-java" :app:assembleCar "$@"
