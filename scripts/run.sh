#!/usr/bin/env bash
# Runs the program. No arguments = interactive menu.
#   scripts/run.sh                          interactive menu
#   scripts/run.sh --batch scripts/demo.txt batch command file
#   scripts/run.sh --cmd "LOAD data/airport_flights.csv" "STATS"
set -e
cd "$(dirname "$0")/.."
[ -d out ] || scripts/build.sh > /dev/null
java -cp out airportchaos.Main "$@"
