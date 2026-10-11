#!/bin/sh
set -eu
cd "$(dirname "$0")"
[ -f lib/sqlite-jdbc-3.53.4.0.jar ] || { echo "Run: sh build.command (internet needed the first time)"; exit 1; }
java -jar EnglishSync.jar
