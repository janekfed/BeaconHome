#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dest=$(mktemp -d)
trap 'rm -rf "$dest"' EXIT
base=app/src/main/java/pl/janekfed/beacondetector
if command -v javac >/dev/null; then compiler=(javac); else compiler=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
"${compiler[@]}" -source 17 -target 17 -d "$dest" "$base/Presence.java" "$base/ScanGate.java" "$base/ScanPolicy.java" "$base/JournalStore.java" tests/PresenceTest.java tests/JournalTest.java
java -cp "$dest" pl.janekfed.beacondetector.PresenceTest

java -cp "$dest" pl.janekfed.beacondetector.JournalTest
