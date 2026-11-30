#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
MODE="${1:-QUICK}"
scripts/build.sh > /dev/null
mkdir -p docs/benchmarks
OUT="docs/benchmarks/benchmark_results_$(echo "$MODE" | tr '[:upper:]' '[:lower:]').txt"
java -Xss8m -cp out airportchaos.Main --cmd "BENCHMARK $MODE" | tee "$OUT"
echo "Saved -> $OUT"
