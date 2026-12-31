# Java side: functions, references, strings and data without Ghidra (M3)

Report of 2026-12-29, corrected on 2026-12-30 after an independent check. Section 6 lists what the check found and what became of it.

## Result

1. **M3 needs no copy of Ghidra's analysis framework.** The decomp keeps the function starts in `config/symbols.txt`. A chain of prototypes (about 2,000 lines of Python and a decoder of 200 lines of Blood) computes code, bodies, purge, references, stack variables, pointers and strings from those starts, the game file and bludra. Against Ghidra, measured with hemo's own facts at every step (section 3):
   - function bodies: 21,727 of 21,741 equal. In 8 of the other 14, Ghidra's own body is cut short
   - references of code in functions: 227,322 of 227,664 equal, 342 lost, 798 extra
   - pointers in data and their references: 15,523 of 15,797 equal, 274 lost, 163 extra
   - relocations for the delinker made from all this: 129,129 of 129,370 equal
2. **References that start in data are needed before M5.** Of 752 addresses that sessions asked `get_xrefs_to` about and that have references, 154 need a reference from data, mostly from a vtable. Without them hemo says "no references" for 130 (measured, `asked.py`). The first version of this report left them out. They are now unit J8.
3. **The reference has mistakes of its own.** Ghidra stopped inside 8 functions, and 11,914 instructions belong to no function. Some of those are real functions that `config/symbols.txt` lacks. The plan must say which side counts (section 1).
4. **Part of the difference is the history of Ghidra's run.** 40 lost references are measured to follow from one analyzer that runs only on later code. 109 more fit an order rule (guess). 28 lost and 14 extra are differences of the prototype's logic, listed by address (section 3).
5. **Four facts come from Ghidra's library data,** not from the code: 39 signatures, 192 comments, 3 call fixups and 324 `printf` prototypes. A small table in text covers them for this game.

Labels: measured (command with result), read (file and line), guess.
Short names: `runs/` is `ref/java-side/runs/`, in a folder that git ignores. `proto/` and the scripts without a folder were prototypes, which are no part of the product. `D/` is the repo `bustin-out-decomp`.

## 1. The reference state for M0

- **Starts: right.** `runs/rebuild1` has 21,741 functions with code and 136 externals. The starts equal those of `config/symbols.txt`, and `rejected.txt` is empty (measured, `ref/java-side/rebuild.log`).
- **Bodies: wrong in 8 functions.** Ghidra stopped where the next bytes were already data or another instruction ("Failed to disassemble ... due to conflicting", measured, `bookmarks.tsv` and `facts.py`):

  | Function | Instructions in Ghidra | From the start |
  |---|---:|---:|
  | 0x00012F80 | 1 | 31 |
  | 0x00020EF0 | 1,721 | 1,782 |
  | 0x00069CC0 | 1 | 3 |
  | 0x0006F4F0 | 442 | 469 |
  | 0x000700C0 | 5 | 125 |
  | 0x00091CA0 | 531 | 537 |
  | 0x00100315 | 3 | 13 |
  | 0x0018FF20 | 93 | 99 |

  `config/symbols.txt` has the short sizes too, for example size 1 for 0x00012F80 (read). So the delinked units of these functions are short as well. Six more bodies differ: 0x0021E8C1, 0x00220670, 0x00223560 and 0x00250A50 share code with another function, 0x00224BC6 goes on after an indirect call that Ghidra marked as not returning, and 0x0026896E goes on after a row of `NOP` (why Ghidra stops there is a guess: its limit for repeated bytes).
- **Code outside functions.** 11,914 instructions belong to no function. Two kinds are in there: switch cases that Ghidra did not attach (0x000C314A to 0x000C4037 belongs to 0x000C30B0, whose body in Ghidra lacks these 784 instructions), and functions that nobody listed. 0x0001F4C0 has a normal prologue, and vtable slots point at 0x00098CC0 and 0x00191C70. The decomp knows 0x0001F4C0 and the gap of 6,689 bytes behind it as F-0026 in `D/docs/FINDINGS.md` (read).
- **Repeatable.** `rebuild1` and `rebuild2` are equal in all 14 tables (measured, `compare.py rebuild1 rebuild2`). Repeated imports differ in the primary label of 9 switch-case addresses, in `symbols` only.
- **How it is made** (`proto/rebuild.sh`, the steps of `D/tools/rebuild-ghidra.sh`): import with analysis gives 10,173 of the functions. A second process creates 11,568 more from `symbols.txt`, removes 1 (0x000975FF) and analyses the changes.
- **Names: missing.** The decomp then runs `bodecomp.sync apply`. It sets the names of functions and data and puts a one-byte `undefined1` at a named address that has no data (read, `D/bodecomp/sync.py`, `apply_names`). The work on the delinker did that step on a copy: 2,960 names set, then 0 differences (measured there, `xbe-delinker.md`, section 4).
- **What `sync apply` changes** is seen against the older copied project: 2,952 function rows and 3,228 symbol rows, all by name, and 4 data rows. Instructions and references differ only through the 7 functions that the old copy lacks (measured, `compare.py rebuild1 project`).

| Table | Rows | One row holds |
|---|---|---|
| functions | 21,877 | start, name, namespace, name source, body ranges, thunk target, no-return, inline, call fixup, convention, signature source, varargs, custom storage, purge, frame, prototype, tags |
| variables | 16,891 | function, param or local, name, type, storage, first use, source, comment. Not for thunks |
| instructions | 743,776 | address, length, text, flow, fall-through and length overrides |
| data | 25,944 | address, length, type |
| strings | 1,986 | address, length, type, value. These are the data rows that hold a string |
| references | 246,373 | from, to, operand (-1 is the mnemonic), kind, source, primary, offset |
| symbols | 29,414 | address, name, namespace, kind, source, primary, entry point. No parameters or locals |
| comments | 192 | address, kind, text. All are from Function ID |
| bookmarks, types, externals, blocks | 3,101, 88, 160, 14 | as named |
| context, equates | 0, 0 | nothing in this program |

The references are 227,664 from code in functions, 2,694 from code outside functions, 15,855 from data and 160 import cells (measured). Of those from data, 58 are in the header, which the loader makes.

## 2. Which analyzers change the result

One import for each analyzer that is off, compared with the import `base1` (`proto/ablation.sh`, `proto/ablation-report.py`). Numbers are rows lost in the import, measured. Lines are Java without comments (`count-lines.py`).

| Analyzer | Lost when it is off | Java classes and lines | Data |
|---|---|---|---|
| Stack | 60,130 stack references, 15,342 variables, 3,461 frames | StackVariableAnalyzer 84, NewFunctionStackAnalysisCmd 573, propagator (next rows) | - |
| X86 Function Callee Purge | 9,980 purges, and through them 21,823 references and 5,639 variables | X86FunctionPurgeAnalyzer 34, FunctionPurgeAnalysisCmd 212 | - |
| x86 Constant Reference Analyzer | 18,348 references, 1,730 strings, 386 functions | X86Analyzer 67, ConstantPropagationAnalyzer 392, its evaluator 328, SymbolicPropogator 2,142, VarnodeContext 1,434 | `x86win.cspec` |
| Create Address Tables | 15,164 data, 681 functions, 82,262 instructions, 525 strings | AddressTableAnalyzer 366, AddressTable 959 | - |
| Decompiler Switch Analysis | 2,453 switch targets, 6,366 labels, 5,679 pointers and bytes of tables | DecompilerSwitchAnalyzer 344, its command 354, options 22, and the C++ decompiler | - |
| Shared Return Calls | 2,443 jumps are no calls, 141 functions, 221 purges changed | SharedReturnAnalyzer 85, SharedReturnJumpAnalyzer 63, SharedReturnAnalysisCmd 355 | - |
| Reference | 388 strings, 17 functions | OperandReferenceAnalyzer 904 | - |
| Data Reference | 83 functions, 1,642 references, 19 strings | DataOperandReferenceAnalyzer 16, on top of the one above | - |
| Function ID | 192 names and comments, 177 functions, 37 signatures, 324 `printf` labels, 60 types | FidAnalyzer 131, ApplyFidEntriesCommand 380, packages `service`, `hash`, `db` 3,814 | 5 `*_x86.fidbf`, 112 MB. 168 of the 192 names are from Visual Studio 2003 or a Visual Studio without a year |
| Apply Data Archives | 38 signatures, 74 parameters, 324 `printf` labels, 177 functions, 60 types | ApplyDataArchiveAnalyzer 271, ApplyFunctionDataTypesCmd 265 | `generic_clib.gdt`. An XBE is no PE file, so it gets the archive of the GNU C library (read, `DataTypeArchiveUtility.getArchiveList`) |
| Variadic Function Signature Override | 324 labels, 22 types | FormatStringAnalyzer 311, FormatStringParser 740 | - |
| Call Convention ID | 37 conventions, all `__cdecl` | DecompilerCallConventionAnalyzer 212 | - |
| Non-Returning Functions - Discovered | 3 flags, 14 bodies. 460 wrong instructions appear | FindNoReturnFunctionsAnalyzer 613 | - |
| Function Start Search | 13 functions and 49 purges lost, 43 other functions appear | FunctionStartAnalyzer 772, shared by the three rows | `x86win_patterns.xml`, `patternconstraints.xml` |
| ... After Code | 78 functions | | the same |
| ... After Data | 10 functions | | the same |
| Xbox XTLID Symbol ID Analyzer | 157 function names | XbeXtlidAnalyzer 77, in `ghidra-xbe` | the table in the extension |
| Call-Fixup Installer | 3 fixups, 53 frames, 355 variables, 1,184 stack references | CallFixupAnalyzer 333 | `x86win.cspec` |
| Xbox Symbol Database Analyzer | 298 function names, 246 labels. 302 function rows change, no function is lost | XbeXbSymbolDatabaseAnalyzer 110 | the program `XbSymbolDatabaseCLI` |
| Subroutine References | 4,598 functions, 7,126 variables, 31,256 references, mostly of the stack. Only 580 instructions | FunctionAnalyzer 117, CreateThunkAnalyzer 40, CreateFunctionCmd 419, CreateThunkFunctionCmd 621, FollowFlow 548 | - |
| Disassemble Entry Points | 11 functions, 411 instructions. Other analyzers find the rest | EntryPointAnalyzer 351, Disassembler 1,233 | - |

All 21 runs of the batch are finished (`ref/java-side/ablation.log`), and all rows are measured.

- **No effect** (measured, `runs/off-group-idle` and `trace-summary.py base1`): Source Language Support, Embedded Media, External Entry References and Function Start Pre Search. They create nothing in the trace. The differences of that run are names from the fifth analyzer in the group, Xbox XTLID.
- **Off by default:** Aggressive Instruction Finder, Condense Filler Bytes, Relocation table synthesizer and Decompiler Parameter ID (measured, `runs/base1/analyzers.tsv`).
- **On only in the second process:** Scalar Operand References and ASCII Strings (measured, `analyzers.tsv` of both runs). Ghidra decides this when the program has no memory yet (read, `ScalarOperandAnalyzer.getDefaultEnablement2`, `StringsAnalyzer.canAnalyze`: both test `getMinAddress() == null`. That this is the moment is a guess). So only code that the second process disassembled has references for `MOV ECX,0x2eb2f4`. The same moment explains why Create Address Tables accepts tables of 2 pointers, although its formula gives 3 for this program (guess; 369 tables of 2 are bookmarked, measured). ASCII Strings never ran (measured, `runs/rebuild1/trace.tsv`).
- **What the starts replace.** Four Function Start searches, Disassemble Entry Points, Subroutine References and most of Create Address Tables are there to find code. With all starts given, their code inside functions follows from the flow alone (measured, next section).

## 3. The cheapest faithful way

### What the prototypes show

All numbers are against `rebuild1`, measured.

**A. The chain on hemo's own facts.** Run order: `facts.py`, `chain.py`, `pointers.py --write`, `loose.py --write`, `asked.py`. `chain.py` runs `facts.py` itself. Outputs: `ref/java-side/{chain,pointers,loose,asked}.txt`.

| Fact | Equal | Not equal | Tool |
|---|---|---|---|
| Instructions in Ghidra's bodies, reached from the starts | 731,862 of 731,862 | 348 more are reached, 72 of them known to Ghidra outside functions | `facts.py` |
| Function bodies | 21,727 of 21,741 | 14, all listed in section 1 | `facts.py` |
| Thunks | 540 of 540 | 0 | `facts.py` |
| Jumps and calls turned into call and return | 2,475 of 2,512 | 37 lost: 36 are thunks, 1 is the indirect call in 0x00224BC6 | `facts.py` |
| Purge (bytes that RET removes) | 21,520 of 21,741 | 221, all unknown in Ghidra | `facts.py` |
| References of code in functions | 227,322 of 227,664 | 342 lost, 798 extra | `chain.py` |
| Stack variables | 16,813 of 16,817 | 4 lost, 122 extra | `chain.py` |
| Pointers in data, with their references | 15,523 of 15,797 | 274 lost, 163 extra | `pointers.py` |
| of these, to a function start | 9,322 of 9,377 | 55 lost, 4 extra | `pointers.py` |
| Strings and wide strings, address and length | 1,863 of 1,898, and 75 of 78 | 38 not equal, 1 extra | `pointers.py` |
| Data that code reads or writes (`undefined1`, `2`, `4`, `8`) | 3,804 of 3,870 | 66, and 17 extra | `pointers.py` |
| Bytes of switch index tables | 0 of 3,616 | Not computed. They belong to J4 | - |
| Instructions outside functions | 9,691 of 11,842 | 2,151 lost, 1,692 extra | `loose.py` |
| Relocations of `.text`, by `reloc_tables.py` of `xbe-delinker.md` on these tables | 129,129 of 129,370 | 232 missing, 46 extra, 9 changed | `runs/own` |

What the chain takes, and from where:

- The starts from `config/symbols.txt`, and the bytes from `default.xbe`. The decoder follows the flow by itself (`codedump ... follow`). It gets no address from Ghidra.
- 3 no-return functions, 3 call fixups and 38 `__cdecl` functions. These will be hemo's text table. The import cells, the header structures and the block table are the loader's.
- Switch tables from bludra. 3 of them need the facts of the program (purge, prototypes), and here these facts came from Ghidra's export.
- **Still from Ghidra's run:** which code the first import already had. It decides only where Scalar Operand References apply (see "The rule for constants").

**B. Single steps with Ghidra's facts as input,** to test the rules alone. `refs.py` gets Ghidra's instruction addresses, bodies, purge, no-return flags, overrides, fixups, conventions, switch targets, import cells, and the code of the first import.

| Fact | Equal | Not equal | Tool |
|---|---|---|---|
| Length of each instruction | 743,776 of 743,776 | 0 | `text.py` |
| Text, as bludra prints it | 560,674 | 183,102 | `text.py` |
| Text after two layout rules: no space after the comma between operands, memory addresses padded to 8 digits | 743,775 | 1 (0x002BE902, a call to 0xA932D10D that bludra prints as a negative number) | `text.py` |
| References of code in functions | 227,487 of 227,664 | 177 lost, 14 extra | `refs.py` |
| of these, made by the instruction itself | 138,007 of 138,008 | 1 lost (`JMPF`) | `refs.py` |
| of these, stack references | 71,287 of 71,287 | 0 | `refs.py` |
| Stack variables | 16,814 of 16,817 | 3 lost, 2 extra | `refs.py` |
| Kind and size of data at the 6,925 addresses that Ghidra defines and code in functions uses | 6,696 | 229, and 89 more only by the rule. The list of targets is Ghidra's | `data.py` |

**The comparisons can fail.** Another purge for one function, or an address changed by 1, changes the counts (`plant.py`: lost 7 to 87 and extra 0 to 80, or lost 8 and extra 2). A minimum table size of 3 in place of 2 loses 756 pointers instead of 274 (`pointers.py --min 3`). `asked.py` gives 752 of 752 on Ghidra's own tables.

### Why rows differ

**The 177 lost and 14 extra of `refs.py`** (`ref/java-side/refs-differences.tsv`):

| Rows | Cause |
|---:|---|
| 109 lost | The target is code, 70 times the middle of an instruction, such as `[ESI + 0x157bc]`. Ghidra refuses such a target only when the code there is already known (read, `SymbolicPropogator.evaluatePureDataRef`). Without that test all 109 come back (measured by the checker, `ref/java-side/verify/rule.py`). They were made before the code was disassembled: for 106 of them Ghidra's log says so, and for the other 3 there was no function yet (measured, `apps/constants/order.sh`). They are wrong references: the constant is an offset in a structure |
| 40 lost | `MOV EAX,imm` or `MOV ECX,imm` in small stubs. They come back when Scalar Operand References also runs on old code (measured, lost `DATA` rows 291 to 251). The second process disassembled these stubs again (measured, `ref/c4/numbers.txt`) |
| 28 lost, 14 extra | Logic of the prototype: which operand gets the reference (0x000FC7E0, 0x0016A4D0, 0x002DFEDE), kind and first element of an indexed table (0x0010E44F, 0x0010E51F, 0x0015E818, 0x0015E821), two targets of `JMP EBX` (0x002B33C1, 0x002B379C), the primary flag at 0x002485F7, constants outside the image (0x000185E0, 0x002977F5, 0x002DD83A), `JMPF` at 0x001070AD, and constants that the prototype does not follow (0x0004A980, 0x0016EA50 to 0x0016EBE0). Not repaired: a port of the Java code has to get these right |

The first version had 48 extra rows. 34 of them were one mistake of the prototype: at a tail call it read EAX from before the call. `VarnodeContext.getRegisterValue` reads the value after it (read, line 1791). It is repaired, and no row was lost by it.

**The chain has more differences** (`chain-differences.tsv`):

- 692 of the 798 extra rows are stack references. Most follow calls whose purge Ghidra does not know, so they are right and still differ (guess). 89 extra rows lie in code that no body of Ghidra has.
- 130 more lost rows are `DATA`. 127 of them point into code that only hemo's whole bodies hold (measured). They are wrong references of Ghidra: it takes offsets such as `[ECX + 0x12fbc]` for addresses, because the cut function 0x00012F80 leaves the code there outside every function (guess from the rule in `evaluatePureDataRef`).
- 36 rows are the thunk jumps of table A: `UNCONDITIONAL_CALL` in Ghidra, `UNCONDITIONAL_JUMP` here.

**Of the 287 relocations that differ,** 170 are missing with a lost reference and 60 with a lost pointer, 22 are extra in code that Ghidra's bodies lack, 16 come with an extra reference, 9 have another addend because the data unit there starts elsewhere, and 10 have no cause yet (measured).

### Switch tables

bludra gave the same targets for 315 of 329 jumps with bare functions. The first version guessed one cause for the other 14. Tests show four (measured, `jumps.py`):

| Jumps | Cause | Test |
|---:|---|---|
| 2 (0x001C6991, 0x001C71BD) | Ghidra keeps unreachable code for this analysis (`SwitchAnalysisDecompileConfigurer.java:47`, read) | Found with bludra's action group `unreachable` off: 317 equal (`build-jumps.sh`) |
| 3 (0x002123E1, 0x00229164, 0x002485F7) | bludra needs the facts of the program | Found with the `program.txt` of `bludra.md`: 319 equal (`build-fact-jumps.sh`) |
| 3 (0x000C3143, 0x002B33C1, 0x002B379C) | Not from the decompiler. The references are gone when the constant analyzer is off, and 5 of the 8 stay without the switch analyzer | `runs/off-*` |
| 6 | They lie in code outside functions, so no function was asked | `functions.tsv` |

- With the facts of the program, one jump has more targets than in Ghidra: 0x00243ECE has 4, Ghidra 1. The code tests `CMP EAX,0x3`, so 4 is right. Ghidra analysed it with less knowledge (guess).
- 4 indexed jumps in bodies have no table on either side: 0x0002AF62, 0x00185F15, 0x00248666, 0x00259037. Their cases are part of the code outside functions.

### The rule for constants

Scalar Operand References makes a reference for a plain number that is an address. Ghidra ran it only on code that the second process disassembled. hemo has no first and second process, so it needs a rule (measured, `chain.py off on later`):

| Rule | Equal | Lost | Extra |
|---|---:|---:|---:|
| off | 226,970 | 694 | 791 |
| on for all code | 227,362 | 302 | 6,106 |
| on for code that the first import lacked, as in Ghidra | 227,322 | 342 | 798 |

**Choice: on for all code, and each such row carries its own source mark.** An agent that asks who uses an address wants these rows. The comparison gets a list of the later code as test data. It demands the marked rows there, and counts the marked rows elsewhere as listed extras. The delinker uses only the rows of the list until parity, because M4 compares `relocs.tsv` byte for byte. It is one filter, so it is easy to undo. When Ghidra's own analysis is started again on all code, it makes the same rows: 5,328 of the 5,331 marked rows elsewhere, and the other 3 are at operands that have another reference there (measured, `ref/c4/later.tsv`).

### Order effects

These facts have no rule in the program. They follow from the order in which Ghidra worked.

- **Purge.** 221 functions have a purge that Ghidra calls "unknown". They have no RET of their own in Ghidra's body and end in a jump or call to another function. For the functions that the second process added, the rule "work by address, and take only what is known so far" gives exactly Ghidra's values, with one exception (0x0005CF40, measured, `facts.py`). For the 97 from the import the same cause is a guess. Unknown purge matters: the decompiler gets it as `extrapop`. 179 functions with code and unknown purge are called, from 458 functions (measured by the checker).
- **One pass is no cleaner.** Creating all functions before the analysis (`proto/one-pass.sh`) still leaves 456 functions with code whose purge is unknown (552 in `rebuild1`; the 136 externals are unknown in both), rejects 3 listed starts and adds 14 others (measured, `runs/onepass`). So another reference does not remove the effect.

### Fact by fact

| Fact | In bludra? | Way |
|---|---|---|
| Function starts, names | - | Read `config/symbols.txt` |
| Bodies, thunks, call-and-return jumps, purge | No. `pkg/program` finds functions through exception tables and has rules only for x86-64 and ARM64 (read, `functions.blood`, `reach.blood:X64, S64, A64`) | Derive from p-code: the rules in `facts.py` |
| References of the instruction | In part. `Reader.step` gives target and kind, but not operand, primary flag or Ghidra's kinds (read, `refs.blood`) | `codedump` shows that `sleigh.Lifter` has the operand handles. Port `CodeManager.addReferencesForInstruction` and `RefTypeFactory` |
| Constant references | No. `reach.blood` has the same purpose with another method | Port `SymbolicPropogator`, `VarnodeContext`, `X86Analyzer` as in `refs.py` |
| Stack references and variables | No | The same propagator with a second evaluator |
| Switch tables | Yes, in the decompiler. Ghidra itself uses the decompiler here | Read `fd.jumps` after a run with the action group `unreachable` off and with hemo's own facts. Take 3 jumps from the constant propagator |
| Strings | `strings.blood` lists texts, with other rules | Port the checks of `OperandReferenceAnalyzer`, 5 characters and a zero |
| Data that code uses | No | Sizes from the propagator, single pointers from `OperandReferenceAnalyzer`, as in `pointers.py` |
| Pointers in data, and the references they give | No | `AddressTable.getEntry` and the checks of `AddressTableAnalyzer`, as in `pointers.py`: runs of 2 or more pointers, then again what they point to |
| Code outside functions | No | Seeds from the pointers, then the flow, as in `loose.py` |
| No-return functions | `ends.blood` proves it, for x86-64 | 3 functions: 0x002230FD, 0x00255E60, 0x00267999. Put them in the table |
| Prototypes and conventions | `pkg/libnames`, `winapi` have others | 39 signatures from Function ID's names and `generic_clib.gdt`. Put them in the table |
| `printf` prototypes at calls | No | 324 places. Table first |
| Call fixups | Yes, the p-code is in `x86win.cspec` | 3 functions: `__security_check_cookie`, `__SEH_prolog`, `__SEH_epilog` |

Two traps:

- **Names do not start call fixups.** `__chkstk` (0x0021F410) and `__EH_prolog` (0x00232464) have fixups in `x86win.cspec`, but the names came through `symbols.txt` after the analysis, so the project has none (measured, `runs/project/functions.tsv`). hemo must not match fixups by name.
- **Stack variables reach the C.** Ghidra sends each `local_10` with a locked name to the decompiler (measured, 335 of 1,087 files in `ref/java-side/asked`). So M2 needs the stack analysis.

## 4. What the matcher batches use

**Matcher batches** (measured): the matcher transcripts hold 68 Ghidra calls. 32 are `disassemble_function`, 12 `read_memory`, 8 `get_functions`, 5 `get_xrefs_to` and 1 `force_decompile`. They compare with the unit objects of the delinker all the time. The reviewer agents decompile more (69 `force_decompile`).

| Order | Use | Facts it needs | Units |
|---:|---|---|---|
| 1 | Unit objects (M4) | Bodies, primary memory references, pointers in `.text`. 9,440 relocations need constant propagation, 2,548 need jump tables (measured in `xbe-delinker.md`). `symbols.tsv` needs the target of every reference, from data too: without references 63,248 of its 89,176 addresses are missing | J1 to J5, J7, J8 |
| 2 | `disassemble_function` | Bodies, instructions, names | J1, J2 |
| 3 | `read_memory`, mostly vtables | The image, and names | loader |
| 4 | `get_functions`: callers, callees, signature | Call references, bodies, purge | J2, J3 |
| 5 | `get_xrefs_to` | Memory references with kind, **from data too** | J1, J5, J8, J9 |
| 6 | `force_decompile`, most of all for the reviewer and in all other sessions (890 of 1,545 calls) | Names, purge, bodies, call-and-return jumps, stack variables, data types and strings at used addresses, switch tables, signatures, `printf` prototypes, fixups, comments | all but J9 |
| 7 | `build/strings.tsv`, 3,522 rows | Data references of code in functions. The script scans the bytes itself (read, `ExportStringRefs.java`) | J5 |
| 8 | `bodecomp.sync`, `gaps` | Starts, names, body start and end, thunk flag | J2 |

**The questions about references, answered by the prototype** (measured, `asked.py`, by source address and kind). Sessions asked about 863 addresses, and 752 have an answer:

| Tables | Equal | "No references" where there are some |
|---|---:|---:|
| Ghidra's, without the references from data | 598 | 128 |
| hemo's own chain, without the references from data | 581 | 130 |
| hemo's own chain, with them | 730 | 3 |

- 22 answers differ. 13 of them lose nothing and only gain rows, for example from the function at 0x0001F4C0, which Ghidra does not have.
- 154 asked addresses have a source in data, and 19 have one in code outside functions.
- 4,162 functions have references only from data, and 8,560 have none.
- **Not used:** bookmarks, stack references by themselves and types.
- **Matchers do not trust Ghidra's signatures.** They count arguments from `ret N` (read, `D/.claude/agents/matcher.md`). So purge is worth showing.

## 5. Port units

Sizes are guesses in lines of Blood, from the size of the prototypes and the Java.

| Unit | Size | Needs | Check |
|---|---|---|---|
| J1 Operands and default references | 400 (200 exist in `codedump`) | `pkg/sleigh` | 743,776 lengths and texts. 138,008 rows with source DEFAULT |
| J2 Bodies, thunks, overrides, purge | 400 | J1, J4 for switch targets, starts | Those columns of `functions.tsv`, with the 14 bodies and the unknown purges listed |
| J3 Library table: signatures, no-return, fixups, comments, `printf` prototypes | 150, and a text file of about 560 rows | - | The same columns, `comments.tsv` |
| J4 Switch tables and their labels | 300 | bludra's decompiler, J2 | 329 jumps, `switchD_`, `caseD_`, `switchdataD_` symbols, 3,616 bytes of index tables |
| J5 Constant propagation, with the rule for constants | 1,200 | J1, J2, J3, J4 | Rows with source ANALYSIS that go to memory or the kernel |
| J6 Stack references, variables, frames | 300 | J5 | 71,287 and 16,817 rows, the frame column |
| J7 Data and strings that code uses | 400 | J5 | Those rows of `data.tsv` and `strings.tsv`, then `build/strings.tsv` |
| J8 Pointers and address tables, and the references they give | 400 | J2, J7 | 15,797 rows of `references.tsv` from data, the pointers of `data.tsv`, then `cmp` of `relocs.tsv` and `asked.py` |
| J9 Code outside functions | 200 | J8 | 11,914 instructions and 2,694 references |

- **Order:** J1 and J3 at once, then J2 with J4, J5, J7, J8, then J6, then J9. J8 comes before M4 is compared and before M5 runs a batch. J6 serves the C text only.
- **Loop between J2 and J4:** the decompiler needs a body to find a table, and the table extends the body. Ghidra repeats both. Do the same until nothing changes.
- **Not in the list:** Function ID (131 + 380 + 3,814 lines and 112 MB of x86 data), type archives (536 lines and 1.6 MB), start search by byte patterns (772 lines). They are for a game without a symbol file. `proto/ghidradb.py` already reads the raw and the packed database files.

## What the plan needs from this

- Say in M0 that the reference is rebuild, then `sync apply`. Keep the tables from before it too: they are what an analysis without names must give.
- Split M3. M3a is code in functions, the data it uses, and all pointers in data (J1 to J8). M3b is code outside functions (J9). M4 and M5 need M3a.
- State which side counts for the 14 bodies. Recommendation: hemo keeps the whole function, and the comparison lists the 14 addresses with the reason. For M4, compare those functions with the extent that `config/symbols.txt` gives, because the target units were cut there.
- Keep the rule for constants as a filter with a list of the later code as test data (section 3).
- Give M3 a check by use as well: `asked.py`, 752 addresses with an answer.
- Compare the C text (M2) with Ghidra's facts as input first, then with hemo's own. Then a difference shows which side it comes from.
- Decide how order effects count. Recommendation: hemo computes its own value, and each difference is a listed row with the reason "order". The count of listed rows may only go down. Wrong references of Ghidra (109 and 127 rows into code) get their own reason.
- Run the chain end to end from the first day, as `chain.py`, `pointers.py` and `asked.py` do, with no table of Ghidra as input. A wrong purge costs hundreds of rows far away from it.
- Take `refs.py`, `facts.py` and `pointers.py` as the description of the rules, not as code to keep.

## Open questions

- Must M3 also equal the 11,914 instructions and 2,694 references outside functions? 19 of the 752 asked addresses have a source there. The prototype finds 9,691 of the instructions. Recommendation: build J9 after M4, show these rows with the mark "in no function", and do not demand equality.
- Real functions are missing in `config/symbols.txt`, for example 0x0001F4C0, 0x00098CC0 and 0x00191C70 (F-0026 in the decomp names the first). Adding them is a change in the other repo. A list from `loose.py` could go there after M3.
- May the library facts be a text file made once from Ghidra? M3 says "without Ghidra", and the one-pager allows text files as input. Recommendation: yes for Bustin' Out, and port Function ID with the second game.

## 6. The independent check

| Finding | What became of it |
|---|---|
| The instruction addresses came from Ghidra, so "exactly the 731,862" was circular | Right. The decoder follows the flow by itself now. 21,727 bodies are equal, not 21,737 |
| 8 bodies in the reference are cut | Right, listed in section 1 |
| 15,855 references from data were missing in the report | Right. `pointers.py` computes them, unit J8 |
| "Nobody uses data that no code refers to", and "J8 can wait" | Wrong statements, removed. `asked.py` measures the use |
| The unit of 10,684 of 11,002 mixed defined data with no data and code | Right. It is 6,696 of 6,925 with Ghidra's list of targets. `pointers.py` needs no such list |
| The inputs from Ghidra were not all named | Named in section 3, and all but one removed from the chain |
| No choice for Scalar Operand References | Chosen in section 3 |
| 68 lost and 48 extra rows without a cause | 40 lost and 34 extra explained, the 34 repaired. 28 and 14 are listed by address |
| "The last 0.1% is mostly history (measured)" | The label was too strong. Now split by cause and label |
| The two layout rules and their script were missing | `text.py` |
| The order by use counted all sessions, not matchers | Section 4 starts from the matcher's calls |
| The cause for the 14 switch jumps was not tested | Tested: four causes. The guess was right for 2 of them |

No finding of the check was wrong. It counts 4,175 functions with references only from data, and this report 4,162. The difference was not examined.
