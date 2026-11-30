#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
rm -rf out
mkdir -p out
javac -d out $(find src/main/java -name '*.java')
echo "Build OK -> out/  (run: java -cp out airportchaos.Main)"
