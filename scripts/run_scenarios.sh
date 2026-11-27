#!/usr/bin/env bash
# Runs the three official scenarios, EACH from a fresh LOAD (never chained),
# and saves the outputs to docs/scenario_results/.
set -e
cd "$(dirname "$0")/.."
scripts/build.sh > /dev/null
mkdir -p docs/scenario_results
for name in A B C; do
  java -cp out airportchaos.Main --batch "scripts/scenario_${name}.txt" > "docs/scenario_results/scenario_${name}_output.txt"
  echo "Scenario ${name} -> docs/scenario_results/scenario_${name}_output.txt"
  grep "TOTALS" "docs/scenario_results/scenario_${name}_output.txt" || true
done
