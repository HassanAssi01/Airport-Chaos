#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
[ -d out ] || scripts/build.sh > /dev/null
java -cp out airportchaos.Main "$@"
