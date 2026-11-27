# AI and Tool-Use Disclosure

The handout (Section 7) asks every team to disclose AI assistance and external sources: the tool, its purpose and the code it affected. This file is our disclosure. **The team must review and complete it before submission.**

## How we worked with AI

We built this project with the help of **Claude Code** (Anthropic), an AI coding assistant, used as a programming partner. Our team was responsible for:

- **Setting the direction.** We gave the assistant the official handout, and asked for implementation support where needed.
- **Reviewing and verifying.** We ran the program, the scenarios and the tests, studied each module, and checked the implementation against the handout requirement by requirement.

Claude Code helped us by:

- **Writing code:** draft implementations of classes, plus the JUnit tests, the scenario and benchmark scripts, and the placeholder dataset generator.
- **Running checks:** compiling, testing and comparing outputs to confirm the simplified version behaves exactly like the original.

## AI tools

| Tool | Purpose | Affected code / files |
|---|---|---|
| Claude Code (Anthropic) | AI pair programmer. Under the team's direction it wrote and simplified the Java implementation of every module, the JUnit tests and the scripts, and drafted the documentation, all from the official handout and our coding guidelines. | All files under `src/` and `scripts/`, plus `README.md`, `pom.xml`, the generated outputs in `docs/` and the placeholder `data/airport_flights.csv` |
| _(add any other tools you used, e.g. ChatGPT, Copilot)_ | | |

## How the team verified the AI-assisted work
_To complete by the team (tick each item and fill in the details):_
- [ ] Each member traced their assigned module by hand and can explain every method.
- [ ] We ran `scripts/run_tests.sh` / `./mvnw test` (16 tests) and `scripts/run_scenarios.sh` after replacing the placeholder CSV with the official file.
- [ ] We checked that no required algorithm uses a library map, set, sort or matrix routine.
- [ ] We changed or rewrote: _(list the parts you modified yourselves)_.

## External sources
- T. H. Cormen, C. E. Leiserson, R. L. Rivest, C. Stein, *Introduction to Algorithms* (CLRS), 3rd/4th ed.:
  - universal hashing and open addressing (ch. 11);
  - perfect hashing (ch. 11.5);
  - binary search trees (ch. 12);
  - counting and radix sort, and the comparison lower bound (ch. 8);
  - the maximum-subarray problem and Strassen's algorithm (ch. 4).
- M. L. Fredman, J. Komlós, E. Szemerédi, "Storing a Sparse Table with O(1) Worst Case Access Time", *JACM* 1984 (the FKS scheme).
- D. E. Knuth, *The Art of Computer Programming* Vol. 3, for the expected probe counts of linear probing used in the benchmark comparison.

## Libraries
- JUnit is used for automated testing only. 
