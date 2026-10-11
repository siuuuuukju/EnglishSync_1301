#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p test-out
javac --release 17 -encoding UTF-8 -d test-out src/*.java tests/SelfTest.java
java -cp 'test-out:lib/*' SelfTest --db
