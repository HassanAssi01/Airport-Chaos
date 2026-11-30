# AI and Tool-Use Disclosure

The handout (Section 7) asks every team to disclose AI assistance and external sources: the tool, its purpose and the code it affected. This file is our disclosure. **The team must review and complete it before submission.**

## How we worked with AI

We built this project with the help of **Claude Code** (Anthropic), an AI coding assistant, used as a programming partner. Our team was responsible for:

- **Setting the direction.** We gave the assistant the official handout, and asked for implementation support where needed.
- **Reviewing and verifying.** We ran the program, the scenarios and the tests, studied each module, and checked the implementation against the handout requirement by requirement.

Claude Code helped us by:

- **Writing code:** draft implementations of classes, plus the JUnit tests, the scenario and benchmark scripts, and the placeholder dataset generator.
- **Running checks:** compiling, testing and comparing outputs to confirm the simplified version behaves exactly like the original.


## How the team verified the AI-assisted work:
- Each member traced their assigned module by hand and can explain every method.
-We ran `scripts/run_tests.sh` / `./mvnw test` (19 tests) and `scripts/run_scenarios.sh` after replacing the placeholder CSV with the official file.
-We checked that no required algorithm uses a library map, set, sort or matrix routine.
-We changed and rewrote code structures that were unnessecary and not required.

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
