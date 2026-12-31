# Bet 3: does Blood 0.0.26 cope with 200,000 lines?

**Bet 3 holds. Run 3 builders at once.** Four also fit when no Ghidra runs: they peak at 6.9 GB of the 16 GB and cause no swapping.

Measured on 2026-12-29 with generated code in the shape of a decompiler (`gen.py` and `bench.py`, two scripts that are no part of the product). Each program prints a checksum that must follow each edit, and planted type errors (one wrong literal, one changed field, one changed signature) and a planted failing test are all reported (`plant.sh`). No row had a wrong exit code. The load average was 7 to 42, because other work ran on the computer, so times are upper bounds.

## One builder, by size

Medians of 3, one package. "Type" is an edit to a type that everything uses, "leaf" is one line in a module that nothing uses.

| Lines | check cold | check leaf | test leaf | test type | dev build leaf | release cold | highest memory |
|---|---|---|---|---|---|---|---|
| 20,000 | 0.9 s | 0.05 s | 0.3 s | 3.9 s | 0.4 s | 3.6 s | 1.1 GB |
| 50,000 | 1.7 s | 0.07 s | 0.8 s | 7.6 s | 0.6 s | 7.9 s | 1.5 GB |
| 100,000 | 1.9 s | 0.04 s | 0.3 s | 10.5 s | 0.5 s | 11.0 s | 2.2 GB |
| 200,000 | 3.2 s | 0.05 s | 0.5 s | 19.9 s | 0.7 s | 15.0 s | 2.8 GB |

8 packages in place of 1 make 200,000 lines slower: 5.0 s for the cold check, 34 s for the cold release build. A real project of this size gives the same picture: bludra, 297,861 lines, checks cold in 7.1 s with 1.8 GB (`ref/prior-art/bludra-check4.log`, one run).

## Builders at once, 200,000 lines each

One loop is edit, check, test and dev build. Each builder has its own copy and cache. Times are median and worst.

| Builders | leaf | module that much uses | type that all use | peak memory over all | swapped out | disk for the caches |
|---|---|---|---|---|---|---|
| 1 | 1.5 s, 3.0 s | 6.7 s, 9.1 s | 17 s, 49 s | 1.9 GB | 4 pages | 0.6 GB |
| 2 | 1.3 s, 3.0 s | 4.9 s, 6.2 s | 18 s, 33 s | 3.9 GB | 0 | 1.2 GB |
| 4 | 1.6 s, 3.3 s | 8.1 s, 10.2 s | 26 s, 43 s | 6.9 GB | 0 | 2.4 GB |

What limits it: the cores. A type edit uses 8 to 9 s of CPU time in a check of 2.6 s, so 4 builders share 12 cores. Memory is not the limit.

## Limits of the compiler

From `limits.jsonl` (measured). None is near what bludra's code has.

- More than about 500 `let` lines in one block are refused ("nesting exceeds maximum resolve depth"). So are 200 nested `if`.
- 2,000 branches in one function take 48 s to check, and 8,000 do not end in 150 s.
- `@derive` on an enum with 2,000 payload cases is refused, and 500 cases take 6.7 s and 2 GB.

## What the plan needs from this

- 3 builders, each in its own worktree with its own cache, about 0.6 GB of disk each.
- Few and large packages. Do not split for build time.

## Not measured

A cache shared by several builders. `bench.py loop --shared` can measure it.
