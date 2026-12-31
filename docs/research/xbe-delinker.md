# XBE loader and delinker (M3 loader, M4)

Research of 2026-12-29. Labels: **measured** (a command gave it), **read** (source, with file and line), **guess**.
Short names for paths: `X` is `ref/xbe-delinker`, a folder that git ignores. `P` was the folder of the prototypes, which are no part of the product. `D` is the repo `bustin-out-decomp`. `L` is `src/main/java/XbeLoader` in `XboxDev/ghidra-xbe`. `R` is `src/main/java/ghidra` in `boricj/ghidra-delinker-extension` at v0.9.3. `B` is `flarialmc/bludra`.

## Result

1. The delinker is the small part. Two Python programs make both of its tables from Ghidra's exported functions, instructions, references, symbols and data. All 129,370 relocations and all 89,176 symbols are equal, names included, and both files are identical byte for byte (measured).
2. The hard part of M4 is M3: Ghidra's references. A rule without references ("a 4-byte operand whose value lies in the image") finds 30,891 of 30,922 absolute relocations in instructions, but also 5,387 that Ghidra does not have (measured).
3. A delink of a project rebuilt from the current `config/symbols.txt` fixes all 6 nonmatching functions: 4187 matched, 0 nonmatching, 110 parked, and `--check` passes (measured).
4. The loader is about 700 lines of Java with one 379-entry table. The Blood prototype gives the same 14 memory blocks as Ghidra (measured). The symbol database is a separate C program and is the only big piece: 53,857 lines of signature data.
5. `hemo` has to produce 2 tables for M4: relocations and symbols. The decomp's own Python cuts the 19,804 unit objects from them. `config/symbols.txt` and the relocations alone do not give the second table: 15,215 of its 89,176 addresses come from the other references and labels of M3 (measured).
6. **The two checks of M4 cannot fail for a delinker that finds nothing.** With an empty relocation table, `relink` and `match --check` both pass, with the same output (measured). M4 needs `cmp` of `relocs.tsv` and `symbols.tsv` with Ghidra's as its real check. Label names do not matter to the two checks (measured), but they do to `unitsplit --compare`.

## 1. The XBE loader

### What it does on default.xbe

| Step | Where | Result on default.xbe (measured) |
|---|---|---|
| Accept a file that starts with `XBEH`, as `x86:LE:32:default`, compiler `windows` | `L/XbeLoader.java:446-449` | |
| Image base from the header | 464-470 | `0x10000` |
| Block `headers` from offset 0 | 472-476 | 0x1000 bytes, read only |
| Entry point: XOR key by kind (Sega, debug, retail, tested in this order) | 478-498 | retail, `0x00100EA2` |
| Label `entry`, external entry point, one-byte function | 500-508, 671-685 | 1 function |
| One block for each section. The rest up to the virtual size is zero. Always readable; write and execute from flags 1 and 4 | 510-527, 580-595 | 13 blocks, 14 with `headers` |
| Kernel thunk table: label, pointer and external reference `xboxkrnl.exe` for each ordinal, up to the zero | 598-661, names at 46-426 | table at `0x002E1C00`, 160 imports |
| Structures: image header, certificate, section headers, TLS, library versions | 526, 532-554 | 24 structures |
| `.XTLID`: a dword and a pointer for each 8 bytes | 556-568 | 479 entries |

TLS gets a data structure at `0x002EB624` and nothing else: no function and no label for callbacks (read, 534-536).

Traps for a port (read):
- The loader passes the raw size to `readByteArray` and then `Arrays.copyOf` to the virtual size (584-585). A section with more raw than virtual bytes is cut. Here `.data` has 0x7988 raw bytes of 0xDBCA0 (measured).
- `.text` and `.rdata` are not writable. Ghidra's decompiler treats memory that is not writable as constant. The prototype `xbe_to_flat.py` marks every zone writable, so the flat file of the current comparison does not test this (read, its line with `0x80000000`). An XBE reader must pass the write flag on, and the reference side too.
- Thunk ordinals index a fixed array of 379 names. An ordinal above 378 would throw (read, 642).

### Symbols of each part

A fresh import without analysis, then each step on its own (`X/loader-steps.sh`, tables in `X/loader`, measured):

| Step | Symbols in memory after it | New named symbols |
|---|---|---|
| Loader | 672: 1 function, 160 kernel labels, 511 default labels | 161 |
| Symbol database analyzer | 1118 | 637 rows, 635 addresses, 634 of them primary |
| XTLID analyzer | 1158 | 327 rows (287 primary, 40 second names at an address that already had one) |

- `XbeXbSymbolDatabaseAnalyzer` starts the native helper `XbSymbolDatabaseCLI` and makes a label `LIB::name` for each line of its output (read, 105-122). It runs just before disassembly (58). By library: DSOUND 305, D3D8 245, XAPILIB 77, XGRAPHC 10 (measured). 6 of the 637 are not addresses but field offsets such as `D3D8::D3DDevice__m_VertexShader_OFFSET` at 0x794. Ghidra labels them in low memory, and a port must do the same.
- `XbeXtlidAnalyzer` looks up each id of `.XTLID` in a table of 1,624 names (read, 48-72, and `XbeXtlidDb.java`). 479 entries, 1 zero, 478 known, 0 unknown (measured). It sets no priority, so it runs with the default `LOW_PRIORITY` of 10000, at the end (read, `AbstractAnalyzer.java:36`). The order matters for which label is primary.
- In a project rebuilt from `symbols.txt`, before `sync apply`: 634 of the 637 database names and 287 of the 327 XTLID names are primary (measured). `sync apply` then replaces 237 and 145 of them by names of `config/symbols.txt`, such as `_SleepEx@8` for `XAPILIB::SleepEx`.

### The native helper

- It ships as an x86-64 program and runs under Rosetta. Built from XbSymbolDatabase v3.1.160 (commit 85523211) with `cc`, one command, it runs natively on arm64 and its output is identical to that of the shipped program on default.xbe (637 lines), Urbz (323) and Metal Arms (362). Measured with `P/xbsdb.sh`, which builds it and compares all three. The outputs are in `X/xbsdb`, the source in `X/ext/xbsdb-src`.
- Size: 1,261 lines of library, 688 + 297 lines of internal headers, about 1,470 lines of hand-written special cases, and 53,857 lines of signature tables (measured with `wc`).
- `config/symbols.txt` already holds the names that count for Bustin' Out. 194 of the 637 addresses are not in it: they are data labels, mostly D3D state variables (measured).

How `hemo` gets the same, in order of cost:
1. Read the names from a committed text file, made once by the helper (637 lines). No port. Enough for Bustin' Out parity.
2. Call the native helper as a separate program. Enough for other Xbox games. Its licence notice in `OOVPA.h` is not the MIT that GitHub shows.
3. Convert the signature tables to data and port the scanner, about 3,700 lines of C. Do this only when a pure Blood tool is wanted. Not needed for parity.

### Where an XBE reader fits in bludra

bludra has two different ways in (read):
- `pkg/program/image.blood:75-77`, `Image.parse`: chooses ELF, Mach-O or PE64 and gives an `Image` with sections, base, entry and language. Everything about functions, references and strings works on it. An XBE needs one more branch here, before `pe.Image.parse`, and a third case in `Format` (line 23), because `Pe` means "Windows, 64 bits" in the rest of the package.
- `pkg/decomp/flat.blood:27-57`, `load_any`: gives the decompiler its memory zones and the read-only property from a flat file. This path is already used on default.xbe and gives equal C. An XBE reader can fill the same zones directly.

**Recommendation:** a package of its own, `xbe`, that returns blocks, entry, thunks and TLS. `hemo` turns its blocks into `env.memory.zones` the way `load_any` does. Leave `program.Image` alone at first: its function finder uses `.pdata` or ELF frames (`pkg/program/functions.blood`), and its reference finder has rules for x86-64 and ARM64 only (`reach.blood`: `X64`, `S64`, `A64`), so neither fits a 32-bit XBE.

`P/xbe_map` is a prototype of the block part in Blood 0.0.26 (about 130 lines and a test). Against Ghidra's block table: 14 blocks, 0 differences. With one size changed in the table: 1 difference and exit code 1 (measured, with a new build). It compares name, start, end, size and flags. It does not test the bytes of a block, the entry point or the thunk table.

## 2. The delinker

### What the decomp runs

`D/tools/delink.sh` opens the project read-only and runs two scripts, then `bodecomp.unitsplit`:

| Script | What it reaches |
|---|---|
| `ExportTextObject.java` | Makes 540 thunks ordinary functions, removes 4 mangled second labels, runs the "Relocation table synthesizer" on `.text`, then the "COFF relocatable object" exporter with default options |
| `ExportDelinkTables.java` | Runs the synthesizer again and writes `relocs.tsv` and `symbols.tsv` with the exporter's own naming and visibility classes |
| `ExportUnits.java` | One export for each unit, over an hour for all. Only a check for `unitsplit --compare` |

### Classes reached, and what they need

| Class (below `R`) | Lines | Needs |
|---|---|---|
| `app/analyzers/RelocationTableSynthesizerAnalyzer` | 346 | Functions with entry in `.text`; defined data in `.text`, walked into arrays and structures (184-201, 228-259). Thunk redirection (315-333) does nothing after `unthunk()` |
| `app/analyzers/relocations/X86CodeRelocationSynthesizer` | 130 | Three operand masks with a prefix byte and one plain 4-byte mask for absolute (66-77); 1, 2 and 4 bytes for relative (94-97) |
| `.../emitters/InstructionRelocationEmitter` | 149 | References from the instruction, its operand masks and bytes (90-134) |
| `.../emitters/AbsoluteInstructionRelocationEmitter` | 58 | Value equal to the reference's target (39-41) |
| `.../emitters/RelativeNextInstructionRelocationEmitter` | 64 | End of instruction plus value equal to the target (43-44) |
| `.../emitters/FunctionInstructionSink` | 41 | Which references count: primary, not to stack or register |
| `.../patterns/SlidingOperandMatcher`, `OperandMatch`, `OperandMatcher` | 198 | The operand's mask must be exactly the pattern, all other bytes zero (87-113) |
| `.../synthesizers/FunctionInstructionSinkCodeRelocationSynthesizer` | 92 | Instructions of each function body (53) |
| `.../AbsoluteDataRelocationSynthesizer` | 60 | Defined pointers (32-54) |
| `.../utils/RelocationTarget` | 91 | Code unit that holds the target, and a symbol at its start, else no relocation (66-90) |
| `program/model/relocobj/*` (5 files used) | 472 | The table |
| `app/util/exporter/CoffRelocatableObjectExporter` | 518 | Memory blocks, symbols, the table |
| `.../coff/relocs/X86_32_CoffRelocationTableBuilder` | 114 | `DIR32` and `REL32`, 4 bytes only; others are logged and left out (70-76, 91-97) |
| `app/util/SymbolPreference`, `SymbolInformationCollector` | 172 | Name: a mangled `?...`, else `_` + primary, else primary (59-73) |
| `app/util/predicates/*` (4 files) | 163 | Static when dynamic, inside a function, or `switchD_...::switchdataD_...`; drop a relative relocation when all primary targets lie in the unit |
| Library `bft-coff` | about 90 KB of source | Writes the COFF file |

The rules that matter, in full (each one checked by the prototype):
1. For each instruction of each function in `.text`, take its primary references to memory.
2. Absolute: a 4-byte operand field whose value is the target. Relative: the operand of a branch that lands on the target, 1 or 4 bytes.
3. The target moves to the start of the code unit that holds it, and the rest becomes the addend. No symbol at that start means no relocation. This drops 24 places.
4. A far jump (`EA`) gets none, because no mask fits. 1 place, `0x001070AD`.
5. Each defined pointer in `.text`, also in arrays, gives one absolute relocation.

### Where the relocations come from (measured)

| Kind | Width | Count | Reference made by |
|---|---|---|---|
| Relative | 1 | 47,802 | the instruction itself. Never written to COFF |
| Relative | 4 | 48,098 | the instruction itself |
| Absolute, instruction | 4 | 21,482 | the instruction itself (`DEFAULT`) |
| Absolute, instruction | 4 | 9,440 | an analyzer (`ANALYSIS`) |
| Absolute, pointer in data | 4 | 2,548 | the data type (`DEFAULT`) |

So 9,440 relocations need the constant-reference analysis of M3, and 2,548 need the jump tables that Ghidra types as pointers. Everything else follows from instructions and function bodies.

## 3. The checks of M4

Run in `X/decomp`, a copy of the repo with `orig`, `tools/wibo` and `tools/xdk` linked. The repo is at 2f46ac2; `config`, `src` and `bodecomp` of the copy are the same (measured with `diff -rq`).

```
python3 -m bodecomp.split                              # config/symbols.txt -> build/target/units.txt
python3 -m bodecomp.unitsplit                          # tables -> build/target/units/*.obj
python3 -m bodecomp.unitsplit --compare <folder>       # against ExportUnits.java
python3 -m bodecomp.relink                             # units -> .text, byte for byte
python3 -m bodecomp.match --check                      # compiles src with VC71, compares with the units
```

In the repo they run as `uv run python -m ...`.

| Check | Old target (2026-11-14) | New target (rebuilt project) |
|---|---|---|
| `split` | 19,797 units in the old list, `split` today gives 19,804 | 19,804 |
| `unitsplit --compare` with 319 units from Ghidra | not run | 0 objects differ |
| `relink` | 0 mismatched bytes, 0 unresolved names, 0 unit problems, exit 0 | the same, exit 0 |
| `match --check` | 4181 matched, 6 nonmatching, 110 parked, 0 error, `functions.csv is stale`, exit 1 | 4187 matched, 0 nonmatching, 110 parked, 0 error, exit 0 |

`unitsplit` takes 2.6 s, `match --check` 86 s to 4.5 min, depending on the load of the computer (measured).

`relink` passes on the old target too, although 7 functions are missing. It compares units with `units.txt`, not with `symbols.txt`. So `relink` alone does not prove M4. `split` must run first, and `match` must run after (measured, and `D` finding F-0085). With today's split list and the old units, `relink` does fail: 14 unit problems, exit 1 (measured, `X/log/tables.log`).

### Files that the delinker must produce

| File | Format | Count in the new target |
|---|---|---|
| `relocs.tsv` | address, `A` or `R`, width, bitmask, target, addend, `-` or `T:` with the primary targets of the instruction | 129,370 lines, 5.2 MB |
| `symbols.tsv` | address, function 0/1, static 0/1, name (UTF-8, may hold `::`) | 89,176 lines |
| `text.obj` | COFF i386: `.text` and `.comment` | 1 file, 5.0 MB |
| `units.txt` | start, end | 19,804 lines, made by `split` without Ghidra |
| `units/*.obj` | COFF i386, one for each unit | 19,804 files, made by `unitsplit` without Ghidra |

`unitsplit` reads only section 2 of `text.obj`: the comment `ghidra-delinker-extension v0.9.3` (read, `D/bodecomp/unitsplit.py`, `comment = parse(...).sections[1]`; measured, the text of the section). A `text.obj` of 137 bytes with an empty `.text` and that comment gives the same 19,804 units (measured). So `hemo` does not need the big COFF export to pass M4. It needs a COFF writer only if it takes over `unitsplit` too, and `D/bodecomp/coffwrite.py` shows how small that is.

`match` reads names from `symbols.tsv` only to turn them back into addresses (read, `D/bodecomp/match.py`, `target_value` and `read_target_table`). The test is under "What the checks do not see".

## 4. The reference

**Where it is:** `X/delink-rebuilt`: `text.obj`, `relocs.tsv`, `symbols.tsv`, 319 units exported by Ghidra itself, the inputs of the synthesis and dumps of functions, symbols and data. The 19,804 units are in `X/decomp/build/target/units`. `P/reference.sh` makes all of it again, in about 5 minutes without the wait for the lock.

**How it was made** (measured, `X/log/reference.log`): a copy of the rebuilt project of [java-side.md](java-side.md), then the repo's real `sync apply` through a private ghidra-mcp server on port 8197 (2,960 names set), then `sync check` (0 name differences, 0 missing, 0 extra), then the two scripts of `tools/delink.sh`, `split`, `unitsplit`, `relink` and `match --check`.

A second reference came from the older project copy plus the 7 missing functions (`X/delink-new`). Its `text.obj`, `relocs.tsv`, `symbols.tsv` and all 19,804 units are identical to those of the rebuilt project (measured). So the reference does not depend on the history of the project.

Compared with `build/target` of 2026-11-14 (measured):

| | 2026-11-14 | Rebuilt |
|---|---|---|
| Relocations | 129,222 | 129,370 (150 new, 2 gone, 1 changed) |
| Symbols | 88,828 | 89,176 (351 new, 3 gone, 21 other names) |
| Units | 19,797 | 19,804 |
| Units with the same bytes in the file | | 19,320 |
| Units with another size | | 7, each before a new function |
| Units with other bytes or relocation places | | 2 |
| Units with only other names | | 468 |

**The 6 nonmatching functions are fixed.** Each one sits right before a function that was created after the old delink (`0x000120C0`, `0x0014B4A0`, `0x001637F0`, `0x001A5DC0`, `0x001A6E20`, `0x001C0A30`), so its old unit was too long. The seventh, `0x0010B780`, comes after `0x0010B770`, which is parked. Issue 160 of that repo had only inferred this cause from the addresses; the new target confirms it.

## 5. The prototypes of the two tables

### Relocations

| Program | Input | Result against `X/delink-rebuilt/relocs.tsv` |
|---|---|---|
| `P/reloc_synth.py` | `DumpDelinkInputs.java`: bytes, operand masks and references as the delinker sees them | 129,370 of 129,370 equal |
| `P/reloc_tables.py` | The shared tables of `HemoExport.java` in `ref/java-side/runs/rebuild1`, and default.xbe. No operand masks | 129,370 of 129,370 equal, 0 extra, output file identical |
| the same, with one reference moved by one byte | | 1 missing, exit code 1 |

The second one matters more. It proves three things:
- Ghidra's operand masks are not needed on this program. One rule replaces them: take a relative field only from a relative branch instruction. Without that rule there are 180 extra relocations: 179 at the zero last byte of the address in `JMP [table]`, and 1 at the far jump (measured; an earlier version of this report said 199, which no run gives again). Ghidra computes operand masks only in Java (`InstructionPrototype.getOperandValueMask`), not in the C++ that bludra follows (read: `rg` over `ref/ghidra-src`). Function ID uses them too (`MessageDigestFidHasher.java:135`), so a port of that analyzer needs them.
- The relocations do not depend on `sync apply`. The tables of `rebuild1` are from before it, and the reference is from after it.
- The labels are not an input. A relocation needs a symbol at the start of the code unit that holds its target. Here each such start is itself the target of a reference, so it has at least a default label. The program no longer reads the exported `symbols.tsv`, and the result is the same (measured).

`P/naive_absolute.py` tests the shortcut without references. 30,891 equal, 31 missing, 5,387 extra. Many of the extra ones look like real addresses that Ghidra did not mark, such as `MOV ECX,0x310b98`. `match` accepts both, because it falls back to the literal bytes when the target has no relocation (read, `_site`). M4 asks for equality with Ghidra, so this is for after parity.

### Symbols

`P/symbol_tables.py` makes `symbols.tsv` from the export before `sync apply`, default.xbe and `config/symbols.txt`. Result against `X/delink-rebuilt/symbols.tsv`: 89,176 of 89,176 addresses, flags and names equal, 0 extra, file identical (measured).

What each input gives, measured by leaving it out (`--without`):

| Left out | Result |
|---|---|
| references | 63,248 addresses missing |
| labels (`symbols.tsv` of the export) | 803 addresses missing, 260 static flags differ |
| defined data | 12 static flags and 2,967 names differ |

| Planted error | Result |
|---|---|
| One function removed | 1 flag differs, exit 1 |
| One label with another name | 1 name differs, exit 1 |
| The references to one address removed | 1 address missing, exit 1 |

The rules (read from `ExportDelinkTables.java`, `SymbolPreference.java`, and Ghidra's `SymbolUtilities.java` and `PointerDataType.java`; checked by the equal result):
1. An address has a symbol when it holds a function or a label, or when a reference points to it. Offcut targets count too, such as `LAB_00012f43+1`.
2. Static: only a default label, or inside a function body, or switch data. A function is never static.
3. A name in `config/symbols.txt` wins. In 12 places that file holds Ghidra's own default name, such as `BYTE_00050ec2`. `sync apply` then sets nothing, so the label stays a default one and static.
4. A label in the namespace of a function follows the new name of the function, such as `GetCASVariable::override::prt_19d0d_33cfa187`.
5. A mangled label wins over the primary one, but only when it is the only mangled one at its address (`0x0021FD24`).
6. Default names: `LAB_`, `SUB_` or `DAT_` by the strongest reference, `s_` and `u_` with 32 characters of the string, `PTR_` with the name of the target and `PTR_PTR` for longer chains, the name of the data type for others, `.member` inside a structure, `+n` for an offset.

Rule 6 is about 80 of the program's lines. M2 needs the same names, because the C text shows them, so they belong in a shared module.

## What the checks do not see

**Label names do not matter** (measured, `P/plain-names.sh`, `X/log/plain-names.log`). The target was built from the prototype's relocations and a `symbols.tsv` made of `config/symbols.txt` plus `LAB_<address>` for every other relocation target: 73,961 symbols, of which 63,825 have the name that Ghidra gives. `relink` passes, and the whole output of `match --check` is identical, exit 0. So these two checks do not need Ghidra's rules for `DAT_`, `PTR_`, `s_` and `switchD_` names.

That table is still not equal to Ghidra's. It has 73,961 of 89,176 addresses: 15,215 are absent, 1,530 of them in `.text`. 224 shared addresses have another static flag. `unitsplit --compare` fails on 127 of the 319 units that Ghidra exported (measured). So `config/symbols.txt` plus the relocations is enough for `relink` and `match --check`, and not enough for equality with Ghidra.

**Missing relocations do not show** (measured, on that target):

| Planted error | `relink` | `unitsplit --compare`, 319 units | `cmp` of `relocs.tsv` |
|---|---|---|---|
| None | exit 0 | exit 0 | exit 0 |
| One relocation removed | **exit 0** | **exit 0** | exit 1 |
| One wrong target | exit 1 | **exit 0** | exit 1 |
| One wrong addend | exit 1 | **exit 0** | exit 1 |
| Wrong target, with an addend that gives the same sum | **exit 0** | **exit 0** | exit 1 |
| All relocations removed | **exit 0** | exit 1, 216 objects differ | exit 1 |

Measured with `P/tables.sh` (`X/log/tables.log`). `unitsplit --compare` sees an error only inside its 319 units, and these errors lie outside them.

`match --check` with all relocations removed: 4187 matched, 0 nonmatching, 110 parked, 0 error, exit 0. Its output is the same as that of the real target, apart from the line of `slot` about the wait. **Not seen** (`X/log/match-no-relocs.txt`).

The reason: without a relocation, the unit keeps the original bytes, which are right by themselves. `match` then compares with those bytes (read, `_site`). So the strict check for M4 is `cmp` of `relocs.tsv` with the reference. It passes today for the prototype.

**The decomp does need the relocations** (measured with `P/tables.sh`, on a copy). Two of its tools read them from the units:

| Tool | With the real table | With an empty table |
|---|---|---|
| `match candidates --min-relocs 1` | 9,626 functions | 0 functions |
| `match candidates 20` | the usual list | another list, different from its first line |
| `trivial generate` | 3,227 kept of 3,273 tried | 2,239 kept of 2,239 tried |

The committed `config/functions.csv` has 3,223 generated functions, so a new `trivial generate` on the new target would change `src/game/trivial` a little. The cause was not examined.

`trivial` reads the target of a small function from its one relocation (read, `D/bodecomp/trivial.py:79-86`). So a lost relocation costs 988 matched functions there, while both checks of M4 pass.

**M4 without the delinker** (measured, the same run). A target built only from the two tables of the prototypes, the 137-byte `text.obj` and `split` gives 19,804 units that are all identical to those of the reference. `relink` passes on them.

**The strict comparison and naming.** The 9 switch-case addresses where repeated imports differ are only in `symbols.tsv`. `relocs.tsv` was identical between two different projects. So `relocs.tsv` can always be compared with `cmp`. `symbols.tsv` can too, while the tables and the reference come from the same import, as here. Against another import, addresses and flags must be equal, and a different name is allowed only at those 9 addresses, each one listed.

## 6. Port units

Sizes are Blood lines, guesses from the size of the Java or Python part, except where a prototype exists.

| Unit | Size | Needs | Check |
|---|---|---|---|
| U1 `xbe`: header, sections, entry, thunk table, TLS, `.XTLID` | 300 (prototype: 114 for the blocks) | nothing | Blocks, symbols and data equal `X/loader/1-loader` (14 blocks, 672 symbols, 1,142 data items, 160 externals) |
| U2 Kernel names and XTLID names as data | 379 + 1,624 rows, generated from the Java | U1 | Symbols equal `X/loader/3-xtlid` |
| U3 Library names from a text file of the native helper | 50, plus 637 rows | U1 | Symbols equal `X/loader/2-xbsdb` |
| U4 Memory for bludra: zones with the write flag | 60 | U1, bludra's `ir.Zone` | The comparison of bare functions in [bludra.md](bludra.md), with `.text` and `.rdata` read only on both sides |
| U5 Relocations: `relocs.tsv` | 200 (prototype: 121 lines of Python) | instructions, function bodies, references, defined data | `cmp` with `X/delink-rebuilt/relocs.tsv` |
| U6 Symbols: `symbols.tsv` | 300 (prototype: 210 lines of Python) | from M3: functions, **all** references with their kind, labels, defined data and structure layouts. Also `config/symbols.txt` and the bytes. Not U5 | `cmp` with `X/delink-rebuilt/symbols.tsv`, then `relink` and `match --check` |
| U7 Units: `unitsplit` and `coffwrite` in `hemo` | 300, optional | U5, U6 with Ghidra's names | `unitsplit --compare` with the 319 units that Ghidra exported: 0 differ. `diff -rq` with the 19,804 units of `X/decomp/build/target/units`, which the decomp's own `unitsplit` made: 0 differ |

U1, U2, U3, U5 and U6 can start now: U5 and U6 can read Ghidra's exported tables until M3 gives its own. So the code of M4 can be finished before M3, and the same two `cmp` then become a test of M3's references, labels and data. M4 itself is done only when they pass on `hemo`'s own tables.

## What the plan needs from this

- Build order: U1 to U4 first, then U5 and U6 on exported tables. Leave U7 out until M5 needs it.
- Change the M4 row: "`relocs.tsv` and `symbols.tsv` are equal to Ghidra's; `split`, `unitsplit --compare`, `relink` and `match --check` pass". Without the first part, a delinker that finds no relocation passes.
- Let U6 depend on M3's functions, references, labels and data, not on U5. `config/symbols.txt` is only the last layer.
- Put the default label names in a module that U6 and M2 share.
- M3 must give references with their primary flag, and defined pointers in `.text`. 9,440 relocations depend on analyzer references, and 2,548 on jump tables typed as pointers.
- Use `X/delink-rebuilt` as the M4 reference, not `build/target` of the decomp repo.
- Pass the write flag of each section to the engine on both sides of the C comparison before M2 counts.
- Take the XbSymbolDatabase names as a text file. Do not port the scanner for parity.
- Do not port the COFF export of the whole `.text`. Only its comment section is read.
- Add `trivial generate` and `match candidates` to the tests of M5. They are the tools that lose results when relocations are missing.

## Open questions

- `build/target` of the decomp repo is still the old one. Running `split`, `rebuild-ghidra.sh`, `sync apply`, `sync check` and `delink.sh` there would fix the 6 functions for real. That is a change in another repo. `config/functions.csv` needs no change: `match --check` passes with the committed file.
- Should `hemo` keep Ghidra's 5,387 missing address operands after parity, or offer them behind an option? Not before parity.
- Is a tool in C for the symbol database acceptable for the other Xbox games, or must that be Blood too?
