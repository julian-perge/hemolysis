# Prior art

**bludra is the one to use.** On the same 300 functions of `default.xbe`, bludra gives C that is byte-equal to Ghidra 12.2 for all 300. mosura gives the same tokens for 31. Measured on 2026-12-29, bare functions.

| Project | What | Result on `default.xbe` |
|---|---|---|
| `flarialmc/bludra` (5036038, Blood, 297,861 lines) | Translation of the decompiler of Ghidra 12.2, with an engine of its own for x86-64 beside it | 300 of 300 equal bytes, 21,738 of 21,741 over the whole game ([blood-fit.md](blood-fit.md)) |
| `jdmichaud/mosura` (658c3604, Rust, 184,816 lines) | Port of the decompiler of Ghidra 12.0.3 | 0 of 300 equal bytes. Equal tokens: 33 against 12.0.3, 31 against 12.2 (measured by a script) |
| `AZGDO/flex` (Blood) | A decompiler of its own for x86-64 | Did not run. Blood 0.0.26 refuses 4 definitions because of undeclared dependencies (`ref/prior-art/flex-build-rel.log`). I stopped there, because it does not follow Ghidra |

Ghidra 12.0.3 and 12.2 themselves give the same C for only 209 of these 300 functions, so a port must name the exact version it follows.

Other Blood projects of the same kind, cloned but not run (`ref/prior-art/ext`): `m4ul3r/blood-decompiler` (121,199 lines), `emmyie/syringe` (109,995), `zaydiscold/exsanguinate` (103,193), `Allianaab2m/kekkijyutsu` (42,582), `PinkGremlin/REX` (14,226), `Noisemaker111/binary-decompile` (10,492). `koute/ghidra-decompiler` is a Rust port. The permission check refused its build, so it is untested.

First-party packages that a trial program called with success under 0.0.26: `xml`, `csv`, `binfmt`, `uint`, `diff`, `mcp`, `bsqlite`.

## Blood 0.0.30 trials on January 1, 2027

The Windows runs used Hemolysis `47a55b4` and the native Blood 0.0.30 release. The comparison inputs are the ten original games and the fourteen extracted code samples in [Consoles](consoles.md). All 24 SHA-1 hashes matched the values in `sample.txt`. The separate Xbox C run used the first 300 rows of the pinned `ref/bare/original.tsv` against `ref/bludra/rebuilt.flat`. All 300 function lengths and hashes matched Ghidra 12.2 in 2.69 seconds after the build.

The repository listing check matched 743,776 Xbox instructions and their p-code. Its sample jobs matched 1,890,010 instructions in eleven stock-language samples and 957,972 in six extension-language samples. The extension jobs include the three CPUs absent from stock Ghidra 12.2, plus GTE, R5900 and Gekko coverage. The PlayStation extension job uses the version without the oversized GTE macros. These are comparisons on extracted bytes. The format refusals below concern loading the input and give no instruction-level result.

Elapsed times are wall-clock observations of single calls after the builds. They include process launch.

| Project and revision | Trial and observed outcome |
|---|---|
| [flex](https://github.com/AZGDO/flex/tree/1645dbc52aef) | Windows. The CLI lock refresh stopped because the current `bsqlite` needs `.Random` outside the `db` package's capability ceiling. The isolated IA-32 decoder ran on the 15 Ghidra instructions starting at `0x110b0` in the Xbox code sample. It recognized 10 and matched their lengths. It marked all five six-byte `FLD` instructions as unknown and assigned them one byte each. |
| [blood-decompiler](https://github.com/m4ul3r/blood-decompiler/tree/e7cdb76da9c9) | Windows. After refreshing the lock, `funcs` rejected the Xbox XBE, the PS2 disc image and both `xapilib.lib` archives. On the Hemolysis `check.exe` x86-64 PE control, `disasm --no-pdb 0x140078990` matched LLVM's four entry instructions in address and bytes. The local project imported, recorded a bookmark and undid it. The disassembly took 0.35 seconds. |
| [Syringe](https://github.com/emmyie/syringe/tree/e14767fd11dd) | Windows and Ubuntu x86-64. The staging command assembled the CLI and a disposable lock refresh selected 0.0.30 dependencies. Native Windows linking stopped because `host/disk.c` requires `libgen.h`. The Linux build ran `functions` on the matching Xbox XBE and returned exit 2 with a format refusal. The same command listed 2,648 rows on the native Syringe ELF executable. That count is a control result without an independent function comparison. |
| [Exsanguinate](https://github.com/zaydiscold/exsanguinate/tree/49670cc45708) | Windows and Apple Silicon. Staging entirely from 0.0.30 source failed on duplicate `binfmt` definitions. Both hosts built with the 0.0.30 compiler and standard library, plus pinned `binfmt`, `xml`, `regex` and `verify` sources. Windows needed a direct `blood build sang.main -o tool.exe` in the staged workspace because the build harness looked for an extensionless file. Both hosts reported an unknown format for the XBE. On Apple Silicon the CLI also reported unknown on all fourteen raw samples, parsed the `/bin/ls` Mach-O control and rejected the archive symbol index of both `xapilib.lib` files. `coff` matched LLVM on architecture, section count, symbol count, symbol-table offset, string-table size and timestamp for both `bitmapa.obj` members. It rejected legacy line numbers in `heap.obj`, `xapiheap.obj` and `random.obj` in both SDKs. |
| [kekkijyutsu](https://github.com/Allianaab2m/kekkijyutsu/tree/87a26a3b2f17) | Windows. A disposable `binsta` test took the output of Ghidra's C++ SLEIGH walker as the expected NES snapshot and compared Hemolysis's 10,676 instruction rows. The snapshot matched. The mismatch helper located a planted change on line 1. |
| [REX](https://github.com/PinkGremlin/REX/tree/5d79d6d6e291) | Windows and Ubuntu x86-64. Windows linking failed on native symbols including `rex_decode_x86_64`, `rex_find_xrefs` and `rex_prefetch_tick`. On Linux `inspect` rejected the Xbox XBE and matched `readelf` on the ELF64 x86-64 DYN control and its entry at `0x49b4a0`. `coff` matched LLVM and Exsanguinate on both extracted `bitmapa.obj` members for architecture, 554-byte size, three sections and timestamps. `ar` reported 375 COFF members and 372 import objects in each `xboxkrnl.lib`. All 375 member sizes per SDK matched 7-Zip in order, excluding the two index entries. REX put the symbol `_XeUnloadSection@4` in the first `import_dll` field. The extracted member separately contains the DLL name `xboxkrnl.exe`. |
| [binary-decompile](https://github.com/Noisemaker111/binary-decompile/tree/ff557989078c) | Windows. After a lock refresh, `symbols` rejected the XBE and both `xboxkrnl.lib` archives as neither PE nor ELF. Using the installed Ghidra 12.2 files, disassembly matched LLVM's four entry addresses and instruction bytes on the same x86-64 `check.exe` control. The wrapper returned warning-free C from Ghidra for the entry. The disassembly and C calls took 0.13 and 0.62 seconds. This wrapper uses Ghidra for C. |
| [BloodyWerk](https://github.com/bernajaber/BloodyWerk/tree/7c9583e78a9a) | Windows and Apple Silicon. Skipped the bootstrap that pins 0.0.25. After the Windows lock refresh, the CLI failed on four missing `std.os.Libc` declarations. On Apple Silicon a disposable 0.0.30 migration refreshed 21 dependencies and propagated the service through Git and terminal code. Independent CLI processes called `getWorkspace`, `updateSettings`, `createProject` and `saveWorkspaceGroup`. Two later reads returned the same active project and saved group. The workflow used a dedicated profile and disposable checkout, with no model calls or sign-in. |
| [Gutted](https://github.com/Stephanvs/gutted/tree/c134501ce370) | Windows. `open` rejected the Xbox XBE. `identify` reported all ten originals and fourteen raw code samples as unknown. In both SDKs, `identify` matched 7-Zip's member order and counts for `xboxkrnl.lib` (375), `xapilib.lib` (106) and `d3d8.lib` (42). Its extracted first `xboxkrnl.exe`, `bitmapa.obj` and `vshader.obj` matched the SHA-256 of the corresponding 7-Zip extract in each SDK. The six archive identify calls took 0.03 to 0.06 seconds each. |
| [blure](https://github.com/mgschiebel/blure/tree/f7b38598120c) | Windows. Updating the grant syntax and lock exposed callers of the removed `binfmt.SpanCursor` API in the MCP build. A disposable build of its 6502 decoder matched all 10,640 lengths and mnemonics from the NES Ghidra Java listing at the listed addresses. The 32,768-byte code sample equaled the PRG bytes of the original iNES file. This measures the decoder alone. |

### Xbox SDKs

7-Zip listed, extracted and hashed `XDKSetup5558.2.exe` and `XDKSetup5849.17.exe` from the local archives. `XDKRecovery5849.6.exe` is a separate archive member. The two setup archives yielded the three Xbox libraries each. The original archives and installers were left untouched. For each SDK, Gutted and 7-Zip independently extracted byte-identical `bitmapa.obj` members on Windows, and Exsanguinate produced identical COFF JSON for both extracts. Exsanguinate on Apple Silicon and REX on Linux inspected the corresponding 7-Zip extracts and agreed on their shared fields.

| Setup file | SHA-256 from 7-Zip |
|---|---|
| `XDKSetup5558.2.exe` | `97171bb0a0e4e229c585cd76a5f5fe01f7e2020beb87bb28e8949eeb1f0de799` |
| `XDKSetup5849.17.exe` | `af1d81c65b8e31c5e1e70145854611be254b4e8755a2e90deabf906489c8d7b0` |

### What to keep

Gutted can list and extract the tested SDK libraries, and Exsanguinate and REX can inspect the verified `bitmapa.obj` members. Keep independent checks for skipped object layouts, archive indexes and imported DLL names. Kekkijyutsu can compare a saved snapshot of the NES listing. The two x86-64 PE controls establish wrapper and instruction-read behavior on that format only. The BloodyWerk run establishes local workspace persistence after adaptation.

Keep Hemolysis and the Ghidra references for XBE, console listings and C parity. Keep 7-Zip for SDK installers and for independent archive checks. These measurements cover the named operations and inputs. No tool retirement, workflow time savings, or model usage savings were established.

## Lesson from mosura that the plan keeps

Its own rule is "port, don't reinvent", and compare the exact intermediate state instead of a similarity score (read, its rules for agents). The numbers above show what the other way costs: after 184,816 lines, 1 function in 10 has the same tokens.
