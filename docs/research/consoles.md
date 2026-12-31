# Consoles: code samples for M1

Report of 2026-12-29. Labels: measured, read, guess. The scripts and patches named here, such as `facts.py`, were prototypes and are no part of the product. Only `proto/consoles/walk.cc` is still in use, by `dev reference walk`.

## Result

**bludra's SLEIGH is equal to Ghidra's C++ SLEIGH on every proven instruction of all 14 samples.** Length, text and raw p-code match on 1,890,010 instructions with 10 stock languages, and on 957,972 with 6 languages of extensions. It also matches on every other aligned position, data included, except 8 where Ghidra's C++ reads past its own buffer and gives a different answer in each run. So M1 holds for bludra as it is, against Ghidra's C++. [measured]

**With three small repairs its C is equal too:** 26,780 of 26,811 functions on 11 samples, Thumb code included. The other 31 give no C on either side. No function differs. [measured, section 4]

- 14 code samples from 10 games are ready. They cover all 10 consoles of the one-pager's table, with the second CPUs of the Genesis (Z80), the SNES (SPC700), the N64 (RSP) and the DS (ARM7). [measured]
- Ghidra 12.2 has a language for 11 of the 14. It has none for the SNES CPU (65816), the SNES sound CPU (SPC700) and the N64 RSP. [measured]
- For three more CPUs the stock language lacks the console's own instructions: PlayStation (GTE), PS2 (Emotion Engine) and GameCube (paired singles). [measured]

## 1. CPU, language id and gaps

Checked against `Ghidra/Processors/*/data/languages/*.ldefs` of the installed Ghidra 12.2, and by decoding the samples. [measured]

| Sample | CPU | Language id in 12.2 | What is missing |
|---|---|---|---|
| `xbox` | Pentium III | `x86:LE:32:default` | Nothing in the sample |
| `ps1` | R3000A with GTE | `MIPS:LE:32:default` | GTE instructions. 439 words in the proven code decode only as generic `cop2`, `lwc2`, `swc2`, `ctc2`, `mtc2`, `mfc2`, `cfc2` |
| `ps2` | R5900 (Emotion Engine) | `MIPS:LE:64:64-32addr` | `lq`, `sq`, MMI and VU0 macro instructions. Stock follows 146,766 instructions, the extension's language 207,064. 154 words get a wrong or generic name in stock, such as `sq` read as `ext` |
| `gamecube` | Gekko | `PowerPC:BE:32:default` | Paired singles and `psq_*`. Stock follows 651,494 instructions, the extension's language 657,760. 4,133 of the extension's instructions have the opcodes 4, 56, 57, 60 or 61. Stock rejects 2,189 of these words and **reads 1,944 as a wrong instruction without an error** (see below) |
| `n64` | VR4300 | `MIPS:BE:64:64-32addr` | Nothing in the sample |
| `n64-rsp` | RSP | none | The whole CPU |
| `snes` | 65816 | none | The whole CPU |
| `snes-spc700` | SPC700 | none | The whole CPU |
| `nes` | 2A03 | `6502:LE:16:default` | Nothing in the sample |
| `genesis` | 68000 | `68000:BE:32:MC68020` | Nothing missing. There is no id for the plain 68000, so this one also accepts 68020 instructions [read: `68000.ldefs`] |
| `genesis-z80` | Z80 | `z80:LE:16:default` | Nothing in the sample |
| `gba` | ARM7TDMI | `ARM:LE:32:v4t` | Nothing in the sample |
| `nds-arm9` | ARM946E-S | `ARM:LE:32:v5t` | Nothing in the sample |
| `nds-arm7` | ARM7TDMI | `ARM:LE:32:v4t` | Nothing in the sample |

**Stock Ghidra misreads GameCube code.** All 1,944 words with a wrong name have the opcode 4, which AltiVec also uses. `ps_add` becomes `vsel` (705 times), `ps_sub` becomes `vmsumshm` (705), `ps_muls0` becomes `machhwu` (16). None of these words is in the stock list of proven code, so the comparisons below do not count them. A clean stock run is therefore no proof of a right GameCube disassembly. [measured, `facts.py gekko`]

Loaders: Ghidra 12.2 has none for these formats, except that a PS2 boot file is a normal ELF, which `ElfLoader` handles, and `MIPS.opinion` lists the ELF machine 8 for MIPS. [read: `ref/ghidra-src/Ghidra/Processors/MIPS/data/languages/MIPS.opinion` line 42 and the list of loader classes. Not run on a whole PS2 ELF]

## 2. The samples

Each is `ref/consoles/<sample>/`: `code.bin` (the bytes), `sample.txt` (language id, entry, load addresses, source path, SHA-1 of the game and of the code), `ranges.txt` (code ranges), `list.txt` (instructions). The games are not in this repo.

| Sample | Game | Entry | Bytes |
|---|---|---|---|
| `xbox` | The Sims Bustin' Out, `ref/default.xbe` | 0x100ea2 | 2,933,732 in 6 sections |
| `ps1` | Crash Bash (USA), `SCUS_945.70` | 0x8002e7b0 | 430,080 at 0x80010000 |
| `ps2` | Super Bust-A-Move (USA), `SLUS_201.15` | 0x100008 | 951,952 at 0x100000 |
| `gamecube` | The Sims Bustin' Out (USA), `main.dol` | 0x80003100 | 2,681,760 in 2 sections |
| `n64` | Snowboard Kids (USA) | 0x80000400 | 1,048,576 (what the boot code copies) |
| `n64-rsp` | Snowboard Kids (USA), graphics microcode | 0x1080 | 3,968 |
| `snes` | A Link to the Past (USA) | 0x8000 | 1,048,576 in 32 banks |
| `snes-spc700` | A Link to the Past (USA), sound driver | 0x800 | 3,998 |
| `nes` | Super Mario Bros. (World) | 0x8000 | 32,768 |
| `genesis` | Sonic Spinball (USA) | 0x200 | 1,048,576 |
| `genesis-z80` | Sonic Spinball (USA), GEMS sound driver | 0x0 | 6,278 |
| `gba` | Sonic Advance (USA) | 0x8000000 | 657,408 |
| `nds-arm9` | Geometry Wars: Retro Evolved (DS Broadcast) | 0x2000850 | 1,975,480 |
| `nds-arm7` | the same | 0x2380000 | 165,876 |

The GameCube game is the same title as the Xbox one, so the two can later be compared function by function. [guess that this helps]

## 3. Proof with Ghidra's own SLEIGH

`proto/consoles/walk.cc` is linked with Ghidra's C++ decompiler. It follows the flow from the entry point and other known starts (NES and SNES vectors, Genesis exception vectors, NES jump tables). Then it tries possible function starts: call targets and typical first instructions. It keeps such a function only if every path decodes, stays in the image, does not overlap known code and does not run through zeros. Everything else counts as data or unknown.

| Sample | Instructions | P-code operations | Undecodable words in followed code | Also found by Ghidra's own analysis | Walker only | Ghidra only |
|---|---|---|---|---|---|---|
| `xbox` | 441,852 | 1,961,901 | 0 | see below | | |
| `ps1` | 54,907 | 122,452 | 1 | 54,704 | 203 | 4,391 |
| `ps2` | 146,766 | 391,189 | 1 | 133,841 | 12,925 | 30,365 |
| `gamecube` | 651,494 | 2,434,106 | 5 | 651,074 | 228 | 4,293 |
| `n64` | 164,634 | 443,304 | 0 | 164,162 | 472 | 15,205 |
| `nes` | 10,676 | 40,344 | 0 | 10,625 | 51 | 15 |
| `genesis` | 32,015 | 188,456 | 0 | 32,015 | 0 | 16,325 |
| `genesis-z80` | 2,502 | 21,139 | 0 | 2,502 | 0 | 36 |
| `gba` | 262,749 | 1,455,162 | 0 | 152,079 | 110,670 | 842 |
| `nds-arm9` | 89,156 | 517,560 | 0 | 89,152 | 4 | 8,360 |
| `nds-arm7` | 33,259 | 224,356 | 0 | 18,617 | 14,642 | 2,672 |

The last three columns come from `analyzeHeadless` on the same raw bytes and entry points, without the walker's result (`cross-check.py`). For `gamecube` they cover the largest of the two segments. Where both have an instruction, the length is the same in all but one case (`gba`). [measured]

I looked at 6 of the 7 undecodable words. Three are instructions that stock lacks: `ei` on the PS2 and two `psq_l` on the GameCube, which the extensions' languages decode. The PS1 one is data behind a `break`. Two on the GameCube decode in neither language, so they are data or a wrong path. [measured with `walk <job> full`]

**How good is the split into code and data?** The Xbox sample has a truth: the 743,776 instructions of the rebuilt project (`ref/java-side/runs/rebuild1/instructions.tsv`). Of the walker's 441,852 instructions, 440,239 (99.63%) start where the project has one, always with the same length. Of the other 1,613, 1,505 lie in bytes that the project leaves undefined, 34 overlap data that the project defines, 3 run into an instruction of the project, and 71 start inside one. The last two groups, 74, are certainly wrong. The 34 are wrong too if the project's data is right. [measured, `facts.py xbox`] The walker finds 59% of the project's instructions. [measured] So the samples are good test input for SLEIGH, but they are not a list of all functions.

With the languages of the extensions:

| Sample | Extension's language | Instructions | P-code operations | Undecodable |
|---|---|---|---|---|
| `snes` | `65816:LE:16:default` | 39,171 | 726,993 | 0 |
| `snes-spc700` | `SPC700:LE:16:default` | 1,318 | 17,488 | 0 |
| `n64-rsp` | `RSP:BE:32:default` | 61 | 97 | 0 |
| `ps2` | `r5900` | 207,064 | 403,855 | 0 |
| `gamecube` | `PowerPC:BE:32:Gekko_Broadway` | 657,760 | 2,603,819 | 3 |
| `ps1` | `PSX:LE:32:default` | 8,732 | 17,606 | 171 |

- `n64-rsp` reaches only 61 instructions, because the microcode dispatches through a table. The sweep in section 4 covers all of its bytes.
- **The PlayStation extension's language does not work with Ghidra's C++ SLEIGH.** Its GTE macros (`gtemac.sinc`) match many instructions at once. The C++ engine reads at most 16 bytes for one instruction (`context.hh` line 101, `context.cc` line 114) and stops with "Instruction is using more than 16 bytes", even on a plain `lw ra,0x14(sp)`. bludra has the same limit (`Fault.TooLong`). [measured]
  Without `gtemac.sinc` (`ref/consoles/ext/psx-plain`) it follows 52,598 instructions and names single GTE operations such as `RTPS`, `NCLIP` and `AVSZ3`. Shorter macros in `inline_c.sinc` and `inline_s.sinc` still hit the limit at 36 positions of the sweep. A clean GTE language needs one constructor for each instruction.

## 4. bludra against Ghidra's SLEIGH

bludra's `sleigh` package loads every language here: the 10 different stock `.sla` files and the 6 of the extensions, delay slots and context changes included. A small program on that package, `apps/listing` today, and `walk <job> list|sweep` (Ghidra's C++) read the same job file and write length, text and raw p-code of each instruction. `compare-sleigh.py` compares them line by line. Both sides use fixed context values for each mode, and a `globalset` is not carried to later instructions.

**Proven code** (`list`), all equal [measured, `ref/consoles/batch1.log`]:

| Language | Samples | Instructions | Equal |
|---|---|---|---|
| Stock (10) | 11 | 1,890,010 | 1,890,010 |
| Extensions (6) | 6 | 957,972 | 957,972 |

The extension row counts the PlayStation language without `gtemac.sinc`, which was run after the log. With it, the 8,732 instructions that Ghidra decodes are equal too.

**Every aligned position in every mode, data included** (`sweep`):

| Sample | Positions | Translated | Equal |
|---|---|---|---|
| `xbox` | 2,933,732 | 2,871,904 | all |
| `ps1` | 107,520 | 99,779 | all |
| `ps2` | 237,988 | 237,390 | all |
| `gamecube` | 670,440 | 668,198 | all |
| `n64` | 262,144 | 245,535 | all |
| `nes` | 32,768 | 22,853 | all |
| `genesis` | 524,288 | 431,922 | all but 8, see below |
| `genesis-z80` | 6,278 | 6,273 | all |
| `gba` | 493,056 | 444,484 | all |
| `nds-arm9` | 1,481,610 | 1,401,435 | all |
| `nds-arm7` | 124,407 | 121,785 | all |
| `ps2`, extension | 237,988 | 237,988 | all |
| `gamecube`, extension | 670,440 | 670,403 | all |
| `ps1`, extension without `gtemac` | 107,520 | 99,417 | all |
| `snes`, extension, 4 modes | 4,194,304 | 4,194,304 | all |
| `snes-spc700`, extension | 3,998 | 3,998 | all |
| `n64-rsp`, extension | 992 | 991 | all |

The other positions decode on neither side.

- **The 8 Genesis positions are a defect of Ghidra's C++, not of bludra.** They are 18-byte 68020 instructions in data. The C++ reads 4 bytes from offset 14 of a 16-byte buffer, so the last 2 bytes come from the pointer behind it (`context.hh` line 114, `context.cc` lines 109 to 122). Two runs of the C++ differ from each other at exactly these 8 addresses. bludra gives zeros. No instruction of the proven code is that long. [measured]
- **A planted error is found.** With one changed bit in bludra's copy of the program, each of the 11 samples has exactly one unequal instruction. [measured]
- For `xbox`, the sweep covers every byte of the 6 code sections, and 743,622 of the project's 743,776 instructions lie there. The other 154 are in `.rdata`, `.data` and `DOLBY`, and are equal too (`ref/consoles/xbox/job-rest.txt`). So all 743,776 are equal. [measured]

**The decompiler on other CPUs.** This goes beyond M1, but it also proves that bludra loads the processor and compiler files. `load-test.py` compares the C text by length and hash, without program data. "Before" is `ref/prior-art/bludra-exact` on up to 300 functions (`ref/consoles/load300.log`). "Now" is the build with the repairs below on every function start of the walker (`ref/consoles/load-all.log`). [measured]

| Sample | Before: functions | Equal | Now: functions | Equal | No C on either side |
|---|---|---|---|---|---|
| `xbox` | 300 | 300 | 7,929 | 7,928 | 1 |
| `ps1` | 300 | 300 | 996 | 996 | 0 |
| `ps2` | 300 | 106 | 1,317 | 1,317 | 0 |
| `gamecube` | 300 | 300 | 9,648 | 9,648 | 0 |
| `n64` | 300 | 129 | 2,146 | 2,142 | 4 |
| `nes` | 300 | 299 | 471 | 470 | 1 |
| `genesis` | 300 | 299 | 472 | 472 | 0 |
| `genesis-z80` | 41 | 41 | 41 | 41 | 0 |
| `gba` | 1 | 1 | 1,921 | 1,901 | 20 |
| `nds-arm9` | 300 (ARM mode only) | 300 | 1,235 | 1,231 | 4 |
| `nds-arm7` | 300 | 299 | 635 | 634 | 1 |

"Before", `nes` and `nds-arm7` have 1 function each without C on either side. `genesis` has 1 real difference, see repair 2.

"No C" means that both sides stop, with "Unable to load 16 bytes" or without an answer after too many restarts. These are bare functions, and some starts may be data.

The three repairs:

1. **`aggressivetrim`, needed for N64 and PS2.** All `mips64*` compiler files hold `<aggressivetrim signext="true"/>`. bludra reads it into `arch.trim_extensions` (`pkg/proto/spec.blood` line 959) and never copies it to `options.aggressive_ext_trim`, which the rule uses (`pkg/ir/env.blood` lines 96 to 100, `pkg/wide/subvar.blood` line 936). [read] One line, in `aggressivetrim.patch`, copies it, and all differences of both samples go away. [measured] The newest bludra on GitHub is still 5036038. [measured, `gh api`]
2. **Apple's `std::sort`, needed for Genesis 0xeb764.** This is not a bludra defect and no longer open. Ghidra's C++ built with GNU's library gives bludra's answer (39,745 bytes, hash 99a65bbb84bd51c6). bludra with our copy of Apple's sort gives the answer of Ghidra for macOS (39,744 bytes, a828a1be6eaf03e7). [measured] It has the same cause as Xbox 0x2B5909, see [bludra.md](bludra.md).
3. **A mode for each address range, needed for GBA and DS.** The flat input had no field for Thumb, so only ARM functions could be tested. The repair adds a line `mode NAME RVA END VALUE` to both sides: a parser line and a `setVariableRegion` loop in the C++, 4 lines in `pkg/decomp/flat.blood` (`Arch.set_context`). bludra needed no change behind its loader. Without these lines for bludra, 59 of 60 GBA functions and 20 of 60 `nds-arm9` functions differ, so the check sees the mode. [measured, `load-test.py --plant 60`]

**Equal C is not yet good C on the GBA.** 1,850 of 1,921 functions print "Could not recover jumptable", because this game returns with `pop {r0}; bx r0` and bare SLEIGH calls that a jump. On `nds-arm9` it is 6 of 1,235, on `nds-arm7` 2 of 635. [measured] In Ghidra the Java side repairs this: `ArmAnalyzer.java` line 99 marks a computed jump to the saved link register as a return. [read, not run on this sample] `hemo` needs that analyzer for the GBA.

## 5. Extensions on GitHub

Read from clones and the GitHub API on 2026-12-29. Lines of code are without tests where that was easy to see.

| Console | Extension | Last push | What it gives |
|---|---|---|---|
| Xbox | `XboxDev/ghidra-xbe` | 2026-10-16 | XBE loader, 1,366 lines of Java. Already in use |
| GameCube | `Cuyler36/Ghidra-GameCube-Loader` | 2026-12-17 | DOL, REL, RSO and symbol maps, plus the Gekko language. 4,082 lines of Java, Apache-2.0, release for 12.2 |
| PS2 | `chaoticgd/ghidra-emotionengine-reloaded` | 2026-10-29 | R5900 language with MMI and VU0 macro mode, ELF relocations, STABS types. 5,353 lines of Java, 2,676 of SLEIGH, Apache-2.0. Successor of the archived `beardypig/ghidra-emotionengine` |
| PS2, second CPU | `Ziemas/ghidra_irx` | 2026-05-31 | Imports of IRX modules. 313 lines, Apache-2.0 |
| PlayStation | `lab313ru/ghidra_psx_ldr` | 2026-11-29 | PS-X EXE loader, GTE language, overlays, PsyQ types and signatures. 10,237 lines of Java |
| N64 | `zeroKilo/N64LoaderWV` | 2026-11-15 | ROM and 64DD loader, signatures. 3,943 lines, uses the stock language |
| N64 RSP | `Random06457/Ghidra-RSP` | 2024-09-18 | RSP language and a small loader. 3,191 lines of SLEIGH, MIT |
| SNES | `kaayzouee/ghidra-65816` | 2026-12-29 | 65816 language and ROM loader. MIT, 1 star. Based on the archived `achan1989/ghidra-65816` |
| SNES | `joshleaves/ghidra-snes` | 2026-05-28 | The same language from `achan1989` with a loader and mirrors of LoROM. MIT, 96 stars |
| SNES | `Raikaru/ghidra-snes-loader` | 2026-11-09 | Loader with data bank tracking. MIT. It needs `Raikaru/ghidra-65816`, which gives a 404 today |
| SNES sound | `Raikaru/ghidra-spc700` | 2026-11-09 | SPC700 language with all 256 opcodes. 534 lines of SLEIGH, MIT |
| SNES SuperFX | `ChekeEdd/ghidra-superfx` | 2026-05-13 | GSU language. Not needed by the sample |
| NES | `kylewlacy/GhidraNes` | 2026-05-31 | iNES loader with many mappers, MMC1 and MMC3 among them. 1,791 lines, uses the stock 6502 |
| Genesis | `lab313ru/ghidra_sega_ldr` | 2024-03-09 | ROM loader, vectors and hardware registers. 1,385 lines, last release for 11.0.1 |
| GBA | `pudii/gba-ghidra-loader` | 2026-02-09 | ROM loader with the memory map and I/O areas. 813 lines, Apache-2.0 |
| GBA | `JidouGhost-TL/ghidra-gba` | 2026-12-12 | Loader and analyzers for Thumb switches, veneers and callback tables. 6,566 lines with tests, MIT or Apache-2.0, 0 stars |
| GBA | `SiD3W4y/GhidraGBA` | 2021-12-13 | Older small loader, 192 lines |
| DS | `pedro-javierf/NTRGhidra` | 2026-10-08 | ARM9 and ARM7 loader, overlays, decompression. 2,767 lines, Apache-2.0 |

`hemo` cannot run these Java loaders. It can read their SLEIGH languages as data, and their loaders show what has to be written. [read]

## 6. Order after parity

A recommendation. It puts first what is closest to the finished tool. The state of the CPU is measured, the effort is a guess.

1. **GameCube.** The Gekko language is ready, the DOL header is trivial (7 text sections), and the sample is the same game as the Xbox one.
2. **N64.** The stock language is enough for the main CPU, and the loader is a copy of 1 MB. Overlays come later.
3. **PS2.** The R5900 language is ready and the file is an ELF. I found no complete language for VU microcode.
4. **PlayStation.** The loader is trivial. The GTE needs a language with at most 16 bytes for one instruction.
5. **GBA and DS.** The stock languages are enough. bludra gives equal C for ARM and Thumb once it knows the mode. The work is in finding the mode of each function, and in the part of `ArmAnalyzer` that turns `bx` into a return.
6. **Genesis and NES.** The stock languages are enough. NES needs mappers.
7. **SNES.** It needs a third-party CPU and tracking of register widths, so it comes last.

## What the plan needs from this

1. M1 can be a run of `compare-sleigh.py`. It takes 12 seconds for the proven code and about 1 minute for the stock sweep, and it needs no new engine work.
2. The Xbox half of M1 holds already: the sweep and `job-rest.txt` cover all 743,776 instructions of the project, against Ghidra's C++. Ghidra's Java SLEIGH, which made the project, is a separate comparison.
3. Compare with Ghidra's C++ only where the instruction has at most 16 bytes. Longer ones give random answers there.
4. Add the repair of `aggressivetrim` to the patches for bludra. It does not matter for x86 (32-bit), whose compiler files do not hold the setting, but every MIPS64 console needs it. It applies on top of the other patches (measured).
5. Pin one language for each of the gaps (GameCube, PS2, SNES, SPC700, RSP), and write a small GTE language for the PlayStation. Never fall back to the stock PowerPC language for the GameCube: it reads paired singles as AltiVec without an error.
6. Give the program format of `hemo` context values for address ranges from the start. ARM needs them for Thumb, and `Arch.set_context` in bludra already takes them.
7. After parity, the GBA needs a port of the return and call detection in `ArmAnalyzer.java`.

## Open questions

- Which language should the Genesis use? Ghidra has no plain 68000. The loader extension takes `68000:BE:32:MC68020`, and so do the samples.
- Third-party languages are not part of Ghidra 12.2, so they need a pin of their own. The compiled files in `ref/consoles/ext/` come from these commits: `chaoticgd` 4c787f8, `Cuyler36` 78f0a72, `lab313ru` psx 8bbd17b, `kaayzouee` 5efe4ac, `Raikaru` spc700 fa51b31, `Random06457` 35fa20e.

## Corrections after the check

An independent agent checked this report. All its corrections were right, and I repeated each one with a run: the 1,944 misread GameCube words, the 1,542 Xbox starts, the cause of the Genesis difference and the date of the GameCube loader. The other 17 dates were right too (`gh api`). I added the Thumb test, the run on all function starts and `facts.py`. The SLEIGH comparison was not run again by me, because neither program nor sample changed and the checker had repeated it from source.
