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

## SDK library checks

Run `tools/bin/dev check sdk-library` for the synthetic cases. The tests use saved text and a stand-in for the Exsanguinate process. Ordinary builds and checks need only the repo's existing dependencies.

Run `tools/bin/dev sdk-library MANIFEST.json` for one local, non-thin archive. The command uses the archive and the executables you supply. Paths are relative to the working directory or absolute. A minimal manifest needs `archive`, `seven_zip`, and at least one sample. Omit optional tools or captures to record a skip.

```json
{
  "archive": "local/example.lib",
  "seven_zip": "7z",
  "gutted": "local/gut",
  "exsanguinate": "local/exsanguinate",
  "llvm_readobj": "llvm-readobj",
  "samples": [
    {"member": 1, "kind": "coff"},
    {"member": 2, "kind": "bytes"}
  ]
}
```

Member numbers start at 1 and follow 7-Zip listing order after the linker indexes. 7-Zip lists two for the tested Microsoft libraries and one for GNU archives with a symbol table. The report keeps those index rows, their sizes, and every data row. It records Gutted's original selectors and compares duplicate names in order. 7-Zip can number duplicates as `2.repeat.obj` or print the same path twice. When 7-Zip prints the same path twice, its extraction returns both payloads. The check uses the listed sizes in order to locate each one. Each sample compares Gutted's extracted bytes with the independent 7-Zip extraction.

Use `kind: "coff"` for a classic object and supply `llvm_readobj`. Exsanguinate is compared with LLVM on machine, section count, timestamp, symbol-table offset, symbol record count, and string-table size. A legacy line-number refusal counts as `unsupported` when LLVM sees line records. An archive index refusal is also `unsupported` when 7-Zip shows the linker indexes. Use `kind: "import"` to check the DLL string in a short import object from 7-Zip. The default `kind` is `bytes`.

REX did not link on Windows in the trial. To capture on a host with a working build, run `rex ar ARCHIVE` and save stdout. If the stop reason is `page_limit`, run `rex ar ARCHIVE --cursor CURSOR` with the exact `next_cursor` from the preceding page. Repeat until the stop reason is `end`. Use one complete response directly or put the responses in order in a JSON array, for example with `jq -s . page1.json page2.json > ar.json`.

For `rex coff OBJECT`, use the same bytes as the 7-Zip sample and save stdout. Add `"rex_ar": {"path": "local/ar.json", "sha256": "LOWERCASE_INPUT_SHA256"}` to the manifest, or add the same object as `rex_coff` on a COFF sample. The hash is for the input archive or object. Record it when capturing to catch accidental reuse for another input.

REX's archive paths and sizes are compared with 7-Zip. Its COFF machine, timestamp, and section count are compared with LLVM, and its object size is compared with the extracted length. For an ordinal import, the reported DLL can be the symbol at the start of the 7-Zip extract. This case appears as `known_difference` with both values. The DLL from the short import header remains the reference.

The command emits one JSON report and returns 1 for a mismatch. A malformed listing, incomplete capture, wrong input hash, or failed reference command exits with an error. A successful exit can include `skipped`, `unsupported`, `observed`, or `known_difference` rows. Count only `match` rows as agreements. Keep 7-Zip for SDK installers and independent archive listing and extraction. Keep LLVM for the COFF reference and classic objects that Exsanguinate refuses.

## Lesson from mosura that the plan keeps

Its own rule is "port, don't reinvent", and compare the exact intermediate state instead of a similarity score (read, its rules for agents). The numbers above show what the other way costs: after 184,816 lines, 1 function in 10 has the same tokens.
