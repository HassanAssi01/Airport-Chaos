# Airport Chaos – CP3

CSC310 Algorithms and Data Structures, LAU – CP3 final project.
Console program for flight scheduling and crisis recovery, written in Java.

**Team:** _Name 1 (ID)_, _Name 2 (ID)_, _Name 3 (ID)_
**Interview tag:** `interview-2026-11-28`

## Requirements

- Java 17 or newer
- Tests use JUnit through the included Maven Wrapper (`./mvnw`), so Maven does not need to be installed.

## Build and run

```bash
scripts/build.sh                                   # compile into out/
scripts/run.sh                                     # interactive menu
scripts/run.sh --batch scripts/scenario_A.txt      # run a command file
scripts/run.sh --cmd "LOAD data/airport_flights.csv" "STATS"
```

## Tests, scenarios, benchmarks

```bash
scripts/run_tests.sh               # JUnit tests (./mvnw test)
scripts/run_scenarios.sh           # scenarios A, B, C, each from a fresh LOAD -> docs/scenario_results/
scripts/run_benchmarks.sh QUICK    # or FULL -> docs/benchmarks/
```

## Commands

Timestamps are `"YYYY-MM-DD HH:MM"` (quotes recommended). Command names are not case-sensitive; flight IDs are.
In a batch file, lines starting with `#` are ignored. Invalid input prints `ERROR: ...`.

| Command | Syntax |
|---|---|
| LOAD | `LOAD <csv_file>` (clears everything first; a bare file name is also looked up in `data/`) |
| STATS | `STATS` |
| LIST_RUNWAY | `LIST_RUNWAY <runway>` |
| FIND | `FIND <flight_id>` |
| ADD | `ADD <id> <airline> <origin> <dest> <runway> "<start>" "<end>" <priority>` |
| CANCEL | `CANCEL <flight_id>` |
| RESCHEDULE | `RESCHEDULE <flight_id> "<new_start>" [<runway>]` |
| CHECK_CONFLICT | `CHECK_CONFLICT <runway> "<start>" "<end>"` |
| RUNWAY_CLOSURE | `RUNWAY_CLOSURE <runway> "<start>" "<end>"` (scenario A) |
| EMERGENCY_INSERT | `EMERGENCY_INSERT [<id> <airline> <origin> <dest> <runway> "<start>" "<end>" <priority>]` (scenario B; no arguments = EM90001) |
| MASS_CANCEL | `MASS_CANCEL "<start>" "<end>"` (scenario C) |
| SORT_PRIORITY | `SORT_PRIORITY [limit]` |
| SORT_ID | `SORT_ID [limit]` |
| ANALYZE | `ANALYZE` |
| BENCHMARK | `BENCHMARK [QUICK\|FULL]` |
| TRACE | `TRACE ON\|OFF` (hash probes, BST paths and neighbors, sorting passes) |
| MATRIX | `MATRIX` |
| PERFECT_HASH | `PERFECT_HASH [rule_id ...]` |
| DELETE | `DELETE <flight_id>` |
| HELP / EXIT | `HELP`, `EXIT` |

Example:

```text
LOAD data/airport_flights.csv
STATS
RUNWAY_CLOSURE R1 "2026-11-27 09:00" "2026-11-27 11:00"
STATS
```

Run `LOAD` again before the next scenario.

## Data

- `data/airport_flights.csv` – **placeholder** generated with `DataGenerator` (seed 2026: 1000 flights, 200 per runway). Replace it with the official file before submission, then rerun the tests and scenarios.
- `data/test/` – small CSV files used by the tests.

## Project structure

```text
src/main/java/airportchaos/
  Main.java
  model/       Flight, FlightStatus
  hashing/     FlightHashTable, PerfectHashTable
  trees/       BSTNode, RunwayBST
  scheduling/  AirportSystem
  scenarios/   CrisisManager, CrisisReport, ReportEntry
  sorting/     SortingAlgorithms
  analysis/    MaxSubarray, SubarrayResult, DisruptionAnalyzer, Benchmark
  matrix/      MatrixOperations, RouteMatrix
  cli/         CommandProcessor, InteractiveMenu
  util/        TimeUtil, CsvLoader, DataGenerator, Trace, AirportException
src/test/java/airportchaos/   JUnit tests
scripts/                      scenario files, demo.txt, shell scripts
docs/                         scenario outputs and benchmark results
```

## AI use

See [AI_DISCLOSURE.md](AI_DISCLOSURE.md).
