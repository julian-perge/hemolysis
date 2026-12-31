# Bet 1: can Blood hold the decompiler's graphs?

**Bet 1 holds.** `flarialmc/bludra` is a translation of Ghidra 12.2's decompiler into Blood, with its full SSA graph, and it gives the same C as Ghidra on `default.xbe`. That is a harder test than the planned one, which was a port of `heritage.cc` and 10 rules on 20 functions. The planned port was not done, because the project took bludra as its engine on 2026-12-29.

Labels: measured, read, guess. All runs on 2026-12-29, bare functions without names, types and prototypes.

| Program and reference | Functions | Equal | Different | No C on either side |
|---|---|---|---|---|
| Rebuilt project, Ghidra's C++ with GNU's library | 21,741 | 21,738 | 0 | 3 |
| Copied project, Ghidra's C++ with Apple's library | 21,734 | 21,730 | 1 | 3 |

Measured with the prototype `compare_c.py`. The step `bare-c` of `dev check` has the comparison with Apple's library today. Equal means the same length and the same 64-bit hash of the whole C text.

- **The check can fail** (measured): one changed bit in one code byte of `sample.flat` makes 1 of 300 functions differ, and the exit code is 1.
- **The one difference, 0x2B5909** (measured): two variables swap numbers. It is equal against a GNU build of the same source. `std::sort` may leave equal elements in any order, and bludra copies the order of GNU's library (read, `pkg/proto/cpp.blood:4`).
- **No C on either side**: 0xB48E0 hangs in the C++ and traps in bludra. `Funcdata::descend2Undef` reads a block edge that does not exist (read, `funcdata_varnode.cc:593`, `pkg/ir/varnode.blood:803`). 0x248570 and 0x258F80 fail in both with "Unable to load 16 bytes".

## The data shape

Read, in `pkg/ir` of bludra: varnodes, ops and blocks stand in vectors and name each other by `u32` index, with a constant `NONE`. The readers of a varnode are an intrusive list (`fd.reads[it].next`). Rules are functions over `mut fd: Fd`. This answers the cyclic references and the missing dynamic dispatch of the bet.

## Not checked here

- A trace after each action and rule. The final C is equal, so no trace was needed.
- C with the names and types of the project: see [bludra.md](bludra.md).
