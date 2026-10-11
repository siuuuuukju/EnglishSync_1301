#!/bin/sh
set -eu
cd "$(dirname "$0")"
command -v javac >/dev/null || { echo "JDK 17 or later is required. Select a JDK in IntelliJ first."; exit 1; }
java tools/Prepare.java
rm -rf out
mkdir -p out
javac --release 17 -encoding UTF-8 -d out src/*.java
jar cfm EnglishSync.jar MANIFEST.MF -C out .
echo "Build complete. Keep EnglishSync.jar, lib, textbooks.csv and textbook_data together."
