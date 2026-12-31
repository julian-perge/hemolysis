# bludra as the engine

Report of 2026-12-29, corrected on 2026-12-30 after an independent check (last section). Labels: measured, read or guess. "Ghidra" is Ghidra 12.2 on macOS. bludra is `flarialmc/bludra` at 5036038. The scripts named here, such as `compare_project.py`, were prototypes and are no part of the product. Their results are in `ref/bludra`, a folder that git ignores.

## Result

- **The C that agents see: all 21,741 functions of a rebuilt project are equal**, text by text, when bludra gets the same program data as Ghidra's own decompiler (measured, `compare_project.py`). That holds for the text of `force_decompile` and for that of `get_functions`. One renamed function in the program data makes 371 functions differ.
- **The rebuilt project does not have the names of `sync apply`.** The copy of the project that the agents use has them, and there all 21,734 functions are equal too, in both texts (measured, `ref/bludra/check-names.log`, `check-functions.log`). 2,979 of these functions have a name of their own in place of 813, 1,814 names have an `@` in them, and 5,611 functions have another C than in the rebuilt project.
- **Bare functions:** 21,738 of 21,741 are equal, none differ, and 3 give no C in either program (measured, `compare_c.py`).
- **Instructions:** all 743,776 agree with Ghidra in length, assembly text and raw p-code (measured, `tools/insns`). One changed byte is found.
- **Datatests:** bludra passes 731 of 733. The other 2 are in one file for a Toy processor that the installed Ghidra does not have. The C++ passes 729 here.
- **Speed:** bludra is 5.1 times as fast as the C++ on the same 4,348 functions, one thread each: 0.34 ms against 1.74 ms for a function.
- **A cold start with program data takes 0.07 s and 94 MB** if only the records are read that the function asks for. All functions of both projects are equal that way (measured, `tools/project/lazy.blood`). Reading everything takes 1.1 s and 461 MB.
- **What this does not show:** the program data still comes from Ghidra, as one text file. hemo has to make that file by itself. That is the work of M3, and section 4 says how many functions depend on each part.

## 1. Taking it over

### Which packages

- hemo needs 34 of the 64 packages in `pkg/`: 132,570 lines and 10,558 lines of tests. It drops 30 packages with 113,652 lines, and `apps/` (measured, `python3 closure.py ref/prior-art/ext/flarialmc_bludra decomp langs sleigh`, which follows `deps` in each `package.blood`).
- Kept: `ir`, `print`, `flow`, `rules`, `types`, `wide`, `proto`, `symbols`, `heritage`, `structure`, `idioms`, `merge`, `calls`, `dmang`, `expr`, `live`, `sleigh`, `share`, `infer`, `parts`, `locals`, `num`, `eh`, `image`, `tries`, `itanium`, `decomp`, `langs`, `arm64`, `words`, `marks`, `sign`, `plain`, `pe`. Add `script` (1,301 lines), a port of Ghidra's console commands, for the datatests.
- Dropped, largest first: `anew` (the x86-64 engine), `prove`, `serve`, `pdb`, `ask`, `program`, `know`, `params`, `match`, `batch`, `typing` and 19 more.
- Of the kept ones, `idioms`, `parts`, `eh`, `tries`, `itanium`, `dmang`, `arm64` and `words` (about 17,000 lines) serve mostly the improvements over Ghidra (guess, from their comments and their users). Cutting them out needs edits in `decomp`, `flow` and `calls`, so it can wait.

### The edits

`adapt.sh` makes the workspace from a checkout, and it can be run again at any time. It changes 5,848 lines: 5,712 only gain or change `pub` or `priv`, and 89 are the switch functions that it cuts out (measured by a diff). What Blood 0.0.26 needs:

1. Five calls of `to_owned` on numbers go.
2. `expr`, `live` and `structure` name one more package in `deps`.
3. Fields marked `priv` become `pub`, because other packages read them.
4. Blood's own pass `rewrite --pass explicit-visibility` marks everything else.

Our own changes are 367 lines in new files (`overlay/`) and six small patches (`patches/`). They make bludra follow Ghidra 12.2 on macOS, not another version, and nothing else:

| Change | Why | Functions |
|---|---|---|
| `std::sort` of Apple's C++ library | Ghidra sorts in 34 places, and equal elements then stand as the library leaves them. bludra copies GNU's. The port leaves the same order as the C++ on 9,582 lists, and a planted wrong limit fails on 559 (`sorts.cc`, `tools/sorts`) | 1 bare (0x2B5909) |
| The largest double gets all 17 digits | Apple's streams do not read a rounded number that is too large, GNU's do | 1 (0x2262E2) |
| Neighbours of an address in steps of 8 | Inside Ghidra the C++ asks for the next symbol only there (read, `database_ghidra.cc:356-388`) | 0 in both projects. Kept because it is Ghidra's rule |
| Characters like `?` and `@` in names become `_` | Ghidra's Java side prints so (read, `IllegalCharCppTransformer`) | 132, and 2,995 in the original project (measured with `SKIP=02`) |
| Comments are printed as they are | bludra writes `*/` in a comment as `* /`, and changes `/*`, backslashes and control characters, also with all switches off (read, `pkg/print/notes.blood:135`, `pkg/plain/plain.blood:111`) | 0 today, 780 of 2,175 with planted comments (measured with `SKIP=05`) |
| The function behind an import is found only by a call | The C++ asks Ghidra for it only then (read, `resolveExternalRefFunction`) | 4 |
| The trap of section 6 becomes an error | One function must not stop the program | 0 |
| No C at all while a switch is on | See "Only the exact path" | 0 |

### Build and check times

Measured with 6 threads while other agents worked, `build.sh`:

| Step | Time | CPU | Memory |
|---|---|---|---|
| Check the engine, empty store | 5.2 s | 20 s | 1.9 GB |
| Release build of a tool with the engine | 11 to 20 s | 49 to 90 s | 3.6 to 3.9 GB |
| Build again after a change in the tool | 2 to 5 s | 5 to 9 s | 2.7 to 3.3 GB |

A release build takes a quarter of the memory of a computer with 16 GB, so several builds have to take turns.

### The best form

**A frozen copy in this workspace.** Blood can take a package from git at a fixed commit (read, `packages.md` of the Blood skill), but Blood 0.0.26 refuses the unchanged sources, so a pinned dependency does not build (measured). Upstream takes no pull requests. Keep `LICENSE` and `NOTICE`, and keep `adapt.sh` with the patches, so that a later commit can be taken over the same way.

### Only the exact path

- Every improvement over Ghidra hangs on one value, `ir.Env.options.better`, and all switches are off by default (read, `pkg/ir/env.blood:26`, `pkg/ir/better.blood:12`). The kept packages ask for them in 338 lines, most of them in `print` (measured).
- Only `batch` and the program `prove` set that value (read, `pkg/batch/recipe.blood:126`, `apps/prove/main.blood:577`). hemo keeps neither.
- **Guard 1:** `adapt.sh` cuts out `Better.turn_on`, `accepted` and `accepted_beside`, the functions that switch by name. A planted call of `turn_on` does not compile (measured).
- **Guard 2:** `Decompiler.begin` fails while any switch is on (patch 06). A planted tool that sets one through a whole new `Options` value, which no text pattern finds, gave no C for 2,175 of 2,175 functions (measured).
- `adapt.sh` also looks for the usual spellings, only to find a mistake sooner.
- With all switches off, bludra also works without "lean mode", which gives another C for about one function in 10,000 (read, comment at `Decompiler.lean` in `pkg/decomp/decompiler.blood`).
- The comparison over all functions is the real guard. It takes 3 to 4 s with 4 processes.

## 2. Instructions and raw p-code

- `ghidra_scripts/HemoProgram.java` writes length, text and raw p-code of all 743,776 instructions of the listing in 3 s. The text is the same as in `ref/java-side/runs/rebuild1/instructions.tsv`.
- `tools/insns` makes them again with bludra: 0 differ in length, 0 in text, 0 in raw p-code, in 0.7 s (measured). With one byte changed at 0x12000, 1 differs in each.
- bludra prints assembly like the C++ (`JMP 0x136d0`). Ghidra's listing is made by Java and differs (`JMP 0x000136d0`, and no blank after a comma). `overlay/sleigh/listing.blood` ports Java's rule in 109 lines.

## 3. Datatests

- `tools/datatests` runs Ghidra's 89 files through `pkg/script`: 733 checks, 731 pass (measured, `ref/bludra/check-datatests.log`).
- `skipnext2.xml` with 2 checks did not run, because `Toy:BE:32:builder.align2` is not in the installed Ghidra. The C++ stops there with the same message (measured, `ref/bin/decomp_test_dbg`).
- "Float print #6" and "#13" pass, and our build of the C++ fails them. Both expect `-NAN`. The installed Ghidra does print `-NAN`, in 6 functions of the project, so the failure belongs to our test build (guess).

## 4. The C with the program's data

### What Ghidra supplies

Recorded over all 21,741 functions with a recorder (`export-c.sh`, `supplied.py`). The export sets up `DecompInterface` as ghidra-mcp's `force_decompile` does (read, `ServiceUtils.java:571`). Ghidra took 103.5 s and failed on no function. The C does not depend on the functions done before: 200 of 200 are the same in a new process (measured, `check_fresh.py`).

- Options: Ghidra sends only `readonly` = on, the C language and the default prototype model. All others are the defaults of the C++.
- 751,720 instructions as p-code, 318,978 answers about addresses, 6,291 about types, 2,409 names of labels, 1,966 strings, 723 imports, 583 bodies of call fixups, 192 comments.
- Known registers are always the same: DF is 0.
- **Structures occur, and are equal.** 8 of the 30 types are structures: the four headers of an XBE, the TLS directory, `tm`, `_IO_FILE` and `_IO_marker`. 24 data symbols have such a type (measured, `program.txt`). Section "What each kind changes" says how many functions show them.
- No function has a union, a jump table override, an equate or a variable in a register. The original project has the same types, comments and prototypes, and more names (measured, `ref/java-side/runs/project` against `rebuild1`).

### From a text file to bludra

- `HemoProgram.java` writes it all as one line for each record, 38.8 MB in 5 s. `check_program.py` compares it with the recorded answers of Ghidra (measured, `ref/bludra/check-answers.log`):

| Answers of Ghidra | Number | Compared with | Different |
|---|---|---|---|
| Raw p-code of an instruction | 751,720 | `pcode.tsv`, and the rule for flow overrides at 2,524 of them | 0 |
| A register asked for as a symbol: always "nothing there" | 235,725 | the answer itself | 0 |
| Symbols in memory, functions, imports, types, namespaces, comments, names of labels | about 94,000 | `program.txt` | 0 |
| Registers with known values | 22,344 | `program.txt` | 0 |
| Bytes and texts | 20,363 | the bytes of the game | 0 |
| Bodies of call fixups, "is this name used", names of registers and operations | 583, 569, 1,867 | not compared, covered only by the equal C | - |

At 273 addresses Ghidra gives p-code although its listing has no instruction there: it decodes the bytes. bludra gives the same for all of them (measured, `tools/insns` on `pcode-extra.tsv`).

- `tools/project/given.blood` (513 lines) reads it. bludra had a decoder for almost every part, so most of it is wiring.

| Program data | Where bludra keeps it |
|---|---|
| Processor and compiler documents, core types | `ir.Env.load`, `types.Factory.read_core`. The `.pspec` and `.cspec` files of the installation as they are, and the core types, 2,678 bytes that are the same in both projects (`specs.sh`) |
| Types | `types.Factory.read_type` |
| Data, labels without data, imports, namespaces | `symbols.Table.decode_mapsym`, `decode_path`. A namespace must own the addresses of its symbols |
| Constant memory | `symbols.Table.set_property`, but not over a symbol that is not marked constant |
| Other functions | `ir.Env.functions` with a `proto.Func`, and a symbol of up to 8 bytes |
| The function's own locals and prototype | `Fd.syms.decode_into`, `Fd.proto`. Ghidra's names for locals become `NameHint`s |
| Prototypes of single calls | `Fd.overrides.put_proto` |
| Jumps that are a call and return | `Fd.overrides.flow`, for the whole program, because a thunk runs on into another function |
| Comments and names of labels | `Fd.add_comment` and `Table.add_label` after the analysis and before printing, as in the C++ |
| Strings, switch tables, registers with known values, p-code | bludra makes them itself, and they come out equal |

### From 192 of 200 to all

The first comparison of 200 functions had 192 equal. The other 8 lacked the bytes of the file header, the constant mark of symbols, namespaces, or `_` for odd characters in names. The first comparison of all functions had 21,650 equal. The 91 others had these causes, all in what bludra was told, none in the engine:

| Functions | Cause |
|---|---|
| 58 | Bodies of call fixups such as `SEH_prolog` were placeholders |
| 18 | Names of labels outside the function's own body |
| 10 | Jumps with an override outside the function's own body |
| 3 | An import of data was taken for a function |
| 1 | The type of an undefined byte |
| 1 | The largest double |

### What each kind changes

Functions whose C is no longer Ghidra's when one kind is left out (measured, `ablate.py`). It is the list of what M3 has to get right, with its weight:

| Left out | Functions that change |
|---|---|
| Data symbols | 5,988 |
| Types of data (all undefined) | 4,091 |
| Names of stack variables | 2,760 |
| Call and return overrides | 2,459 |
| Names of functions (all FUN_address) | 2,445 |
| Stack bytes that a function pops (extrapop) | 2,409 |
| Constant memory (all writable) | 1,844 |
| Names of labels | 1,014 |
| Imports of the kernel | 436 |
| Call fixups | 431 |
| Prototypes of functions | 423 |
| Symbols without data | 249 |
| Comments | 192 |
| Prototypes of single calls (printf) | 90 |
| Names of the fields of structures | 26 |
| Structures as types of data (undefined in their place) | 17 |
| Does not return | 13 |
| Symbols of undefined constant bytes | 8 |

Of a stack variable only the name and the place count. With 1 byte as the size of all of them, the C of all 21,741 functions stays equal (measured, unit C5).

### How far from every function equal

- With Ghidra's program data: done, 21,741 of 21,741.
- Without Ghidra, hemo has to make: function starts and bodies, stack bytes that a function pops, names and sizes of stack variables, jumps that are calls, data symbols with their types, names of labels, prototypes of library functions and of `printf` calls, call fixups, and "does not return". Ghidra makes these in its analyzers and in the import scripts.
- hemo also has to make the type records, 30 here with 8 structures, and the core types. The core types do not depend on the program (guess, from the two equal projects), so a file with them is enough.
- Not covered, because this project has none: unions, jump table overrides, equates and register variables. `given.blood` stops with an error at a jump table override. bludra has decoders for the others, not tested here.
- `get_functions` of ghidra-mcp prints comments with `//` and also those at the end of a line (read, `FunctionFacts.java:99`). 1,484 functions have another text there than from `force_decompile`, in each project. bludra gives both texts, by four printer options: 21,741 of 21,741 and 21,734 of 21,734 are equal (measured, `export-functions.sh`).
- The projects have no comment at the end of a line. So `HemoComments.java` planted 14,708 of them, and 22,832 of the three other kinds, in every 10th function of a copy: long texts, line ends, `*/`, backslashes, letters outside ASCII. Both texts are equal for all 2,175 functions, and for all 2,174 of the original project (measured).

## 5. Speed and memory

Measured by `measure.py`, one thread, best of 3 runs that differ by less than 3 %, while other agents kept the load at 5 to 9. The C++ is our own `-O2` build, not the installed `decompile`. Both programs read the same file of bare functions and print the length and hash of the C:

| | bludra | C++ |
|---|---|---|
| Start and one function | 30 ms, 32 MB | 30 ms, 30 MB |
| 4,348 functions, spread over the program | 1.49 s, 205 MB | 7.57 s, 177 MB |
| One function | 0.34 ms | 1.74 ms |
| Program data read in full, start and one function | 1.10 s, 466 MB | not measured |
| Program data read in full, 4,348 functions | 2.59 s, 687 MB | not measured |
| Program data read in full, all functions | 8.2 s, 711 MB | not measured |
| **Only the records asked for, start and one function** | **0.07 s, 94 MB** | not measured |
| Only the records asked for, 4,348 functions | 3.78 s, 202 MB | not measured |

- Loading the language is cheap: the program with no function to do needs 30 ms, and that includes finding and reading the processor files.
- **Reading only what a function asks for** (`lazy.blood`, 110 lines): find the lines of `program.txt`, and read types, namespaces and memory. Then do the function with what is known, look at what it asked, read those records, and do it again until it asks nothing new. bludra records the questions (`Decompiler.asked`), and does the same for a .pdb. A function needs 1.7 rounds and 3.6 records on average. The files were in the memory of the system, so a first call after a restart of the Mac is slower.
- The first try had 5 wrong functions, because the symbol of a function is up to 8 bytes long and not one. The comparison found them.
- A full load took 2.1 s before. Half of it was a table of constant ranges that got 21,741 function bodies which lie in constant memory anyway. Without the 370,000 symbols for undefined constant bytes it takes 0.9 s and 134 MB.
- **Memory:** a process with the full table needs 640 MB after 1,000 functions and 711 MB after all. So it grows little with the number of functions, and 8 such processes would need more than 5 GB. With only the records asked for, 202 MB after 4,348 functions.
- Ghidra needs 103.5 s for all functions in one process, and bludra 4 s with 4 processes.

## 6. Functions that fail

With the program's data no function fails. Without it, 3 of 21,741 give no C in either program (`ref/bludra/c-bare/no-c.tsv`):

- **0xB48E0**, the trap. Cause (measured with a C++ build that prints the place): `Funcdata::branchRemoveInternal` drops an input from each MULTIEQUAL at the start of a block, and stops at the first op of another kind. Here a rule has turned the MULTIEQUAL of ESP into `ESP = ESP(i) + -12`. The one of EAX behind it keeps an input for an edge that is gone, and `descend2Undef` reads that edge. The C++ then reads memory that is not its own, and hangs until the time limit. With `continue` in place of `break` it gives good C.
- It is a mistake of Ghidra's. Only the bare run meets it, because there the last jump of the function runs on into 0xB4850. In the project that jump is a call and return.
- **How hemo handles it:** patch 03 turns the trap into an error for that one function. The repair itself is an improvement over Ghidra, so it waits until after parity.
- **0x248570 and 0x258F80** (`no-c.tsv` counts from the image base, 0x10000): "Unable to load 16 bytes", a jump out of the program. bludra gives the same error as the C++.
- A trap in Blood still ends the whole process. A server should therefore run functions in a process that it can start again (guess).

## How to run it

The product has these comparisons now. `dev reference make` makes the data with Ghidra. The steps `facts-c`, `facts-all`, `bare-c`, `listing` and `datatests` of `dev check` compare. `hemo dec 0x001B8A60` prints the C of one function.

## What the plan needs from this

1. **M1 for x86-32 is proven in the prototype, and so is M2 with Ghidra's program data.** What is left of both is to move it into product code with the comparisons as tests.
2. Take bludra as a frozen copy: 35 packages, `adapt.sh`, `overlay/` and `patches/`. Do this first, because everything else builds on it.
3. Make the records of `program.txt` the border between the analysis and the engine. Then M3 can be checked record by record against Ghidra's file, and each step also by the count of equal functions.
4. Order M3 by the table in section 4: data symbols and their types, names of stack variables, call and return overrides, stack bytes, constant memory, labels.
5. The reference is Ghidra **on macOS**. Ghidra on Linux gives another C for 0x2B5909 as a bare function (measured with a GNU build), and probably for 0x2262E2 (guess).
6. **E3, the fast start, is solved in the prototype:** 0.07 s against the limit of 0.3 s. `pkg/program` (B3) needs an index of the records by address, and should read a record only when a function asks. No server and no binary image is needed for that.
7. **E3 has to know both printer styles**, since `get_functions` and `force_decompile` give different texts.
8. **Type records need an owner:** B1 for the 5 structures of the file headers, C1 for `tm`, `_IO_FILE` and the other library types. hemo also needs a file with the core types. The processor and compiler files of Ghidra are used as they are.
9. A1 takes the two guards of "Only the exact path", and patch 05 for comments.
10. One release build at a time, 3.9 GB.

## Open questions

- Will the decomp need structures or prototypes from users later? All that the projects have come from the loader and from Ghidra's libraries. If so, hemo needs a text format for them. The way into the engine is tested.
- Comments that end a comment, `*/`: Ghidra prints them, so hemo does. bludra makes them harmless so that nobody can put code into the C. After parity that could come back as an option.

## What the independent check changed

- "No function has a structure" was wrong: 8 structure types, 24 data symbols, and the C of 26 functions names a field.
- "The file is equal to every recorded answer" was wrong: the script had looked at 94,000 of 1.15 million. Now it compares all but 1,152 answers and the names that Ghidra gives once, and it fails on a kind of question that it does not know.
- "The processor and compiler documents must be those that Ghidra sends" was wrong. The installed files give the same C for all functions, so `specs.py` is gone.
- The text of `get_functions` was not tested, and the guard against improvements had a hole. Both are done.
- Found in this round, not by the check: the patch for neighbours in steps of 8 had no effect, because a copy of the symbol table lost its mark. It has one now, and still no function changes. And bludra changes some comments even in its exact mode (patch 05).
- All comparisons, the ablation and the speed were run again on the final state (`ref/bludra/check-final.log`). The equal counts and the older rows of the ablation are the same as before. I found no error in the findings.
