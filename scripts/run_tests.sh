#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
if [ -x ./mvnw ]; then
  ./mvnw -q test && echo "All tests passed."
elif command -v mvn > /dev/null 2>&1; then
  mvn -q test && echo "All tests passed."
else
  echo "Neither ./mvnw nor mvn found. Install Java 17+ and run ./mvnw test" >&2
  exit 1
fi
