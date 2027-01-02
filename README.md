# Hemolysis

Hemolysis is a command line decompiler for original Xbox games. Its command `hemo` turns the machine code of a game back into C, and says who calls what and what is in memory. It gives the answers of [Ghidra](https://github.com/NationalSecurityAgency/ghidra) 12.2, without Ghidra, Java, a project file or a server.

```console
$ hemo dec ShowLoadBar
// 0x00097330 ShowLoadBar 82 bytes, 16 lines, callers 0x000E7C00

void __fastcall ShowLoadBar(int param_1)

{
  if (*(char *)(param_1 + 0x44) == '\0') {
    *(undefined4 *)(param_1 + 0x48) = 0;
    *(undefined4 *)(param_1 + 0x4c) = 0;
    *(undefined1 *)(param_1 + 0x44) = 1;
    FUN_000fe8c0(param_1);
    FUN_000fd140(DAT_00310c28,"showLoadBar",0,0,0);
    *(undefined1 *)(param_1 + 0x50) = 0;
    FUN_000e59a0(2);
  }
  return;
}
```

It is made for matching decompilation, where people and AI agents rewrite a game function by function until the compiler gives the same bytes. Many of them can ask at the same time.

**One game works so far: The Sims Bustin' Out.** You need your own copy of it, because the game is not in this repo. [What it cannot do](#what-it-cannot-do) says why other games have to wait.

## Try it

You need Windows 10 or 11 (x86-64) or macOS 15 or newer (Apple silicon), git, about 4 GB of free memory, and [Blood](https://github.com/anomalyco/blood) 0.0.30, the language that hemo is written in. On Windows, Blood needs Clang 16 or newer, the Microsoft C++ Build Tools, and the Windows SDK. On macOS, it needs Apple Clang 17 or upstream Clang 18 or newer. An earlier version gave the same C on macOS. Linux has not been tried.

1. Build it, in a clone of this repo. This makes `hemo` in `tools/bin`:

   ```sh
   blood run dev.main -- build
   ```

2. Put `tools/bin` on your `PATH`, and these files into a folder of your own:

   | File | What it is |
   |---|---|
   | `default.xbe` | The program on the disc of the game: 3,211,264 bytes, SHA-1 `cd46fd3bf40471823076ca795fec9b1feda4f984` |
   | `symbols.txt` | Where each function begins, and its name: [config/symbols.txt](https://github.com/julian-perge/bustin-out-decomp/blob/main/config/symbols.txt) of bustin-out-decomp |
   | `bustinout` | The names of library functions: a copy of the folder [games/bustinout](games/bustinout) |
   | `config/hemo.json` | `{"game": "default.xbe", "symbols": "symbols.txt", "tables": "bustinout"}` |

3. Ask, in that folder:

   ```console
   $ hemo funcs LoadBar
   00097330    82  string  ShowLoadBar
   000973B0   304  string  DrawLoadBar
   000974E0   139  string  SetLoadBarProgress
   00097570    68  string  HideLoadBar
   000975C0    39  string  SetLoadBarVariable
   000975F0   109  string  GetLoadBarVariable
   ```

The first question about the code takes some seconds, because hemo then analyzes the whole game. It keeps the result in a cache. After that, one call takes 0.05 to 0.25 seconds.

## What it can do

| Question | Command |
|---|---|
| What does this function do? | `hemo dec AT` |
| Which instructions does it have? | `hemo dis AT`, and `hemo pcode AT` for Ghidra's p-code |
| Who calls it, and what does it use? | `hemo func AT` |
| Who refers to this address? | `hemo refs AT` |
| What is in memory there? | `hemo mem AT` |
| Which function uses this text? | `hemo strings TEXT --by-func` |
| Where is this instruction, or are these bytes? | `hemo find ins PATTERN`, `hemo find bytes HEX` |
| Which functions and data have a name? | `hemo funcs TEXT`, `hemo data TEXT` |
| Which files are in use? | `hemo info` |
| What is wrong in `symbols.txt`? | `hemo check` |
| Relocations and symbols, to cut the game into object files | `hemo export DIR` |
| All of this for an AI agent | `hemo mcp` |

`AT` is an address such as `0x00097330`, or a name. Most commands take several. `--json` gives one JSON object in each line, and `hemo COMMAND --help` has all options and an example.

### Examples

Every place that refers to a function or a text:

```console
$ hemo refs HideLoadBar 0x002E6ACC
0x00097570 HideLoadBar 4
  000E6286  call  FUN_000e6270
  000E7BD6  call  FUN_000e7bc0
  000E80D3  call  FUN_000e80c0
  000E8139  call  FUN_000e80f0
0x002E6ACC s_showLoadBar_002e6acc 1
  00097362  data  ShowLoadBar
```

Facts about one function:

```console
$ hemo func ShowLoadBar
0x00097330 ShowLoadBar 82 bytes 0x00097330..0x00097381
tier      string  string:0x002E6ACC
signature unknown, see hemo dec
callers   1: 0x000E7C00
callees   3: 0x000E59A0 0x000FD140 0x000FE8C0
refs      3: 0x002E6ACC 0x00310C28 0x00321C40
```

A table of functions in memory, with the name behind each word:

```console
$ hemo mem 0x002E6E38 --bytes 16
002E6E38  0009F620  FUN_0009f620
002E6E3C  0009EAB0  UpdateBuildMenu
002E6E40  0009C6B0  FUN_0009c6b0
002E6E44  00124700  FUN_00124700
```

The functions that use a text:

```console
$ hemo strings LoadBar --by-func
00097330  ShowLoadBar  002E6ACC  showLoadBar
000974E0  SetLoadBarProgress  002E6AE0  resetLoadBar
00097570  HideLoadBar  002E6AF4  hideLoadBar
000975C0  SetLoadBarVariable  002E6B00  loadbar_ready
```

All instructions of a kind. A long list is cut, and says so:

```console
$ hemo find ins call "+ 0x1b8]" --limit 3
00038E69  FUN_00038d00  CALL dword ptr [EAX + 0x1b8]
00039E85  FUN_00039e30  CALL dword ptr [EDX + 0x1b8]
0003A884  FUN_0003a7e0  CALL dword ptr [EDX + 0x1b8]
... 151 more, use --limit 154
```

The files that [bustin-out-decomp](https://github.com/julian-perge/bustin-out-decomp) needs to compare its own source with the game:

```console
$ hemo export build
wrote build/target/text.obj, 133 bytes
wrote build/target/relocs.tsv, 128865 rows
wrote build/target/symbols.tsv, 89029 rows
wrote build/strings.tsv, 3561 rows
```

To rename something, edit its row in `symbols.txt`. The next answer has the new name.

### For AI agents

`hemo mcp` serves the same commands over [MCP](https://modelcontextprotocol.io), with the same text as in the shell. This goes into `.mcp.json` of a project that has `config/hemo.json`:

```json
{"mcpServers": {"hemo": {"type": "stdio", "command": "hemo", "args": ["mcp"]}}}
```

[skills/hemo/SKILL.md](skills/hemo/SKILL.md) tells an agent which command to take and how to read the answers.

## How exact it is

Every fact was compared with what Ghidra 12.2 says about the whole game, on Windows on 2026-12-31. A comparison says equal or not equal, and never "similar". What is not equal, and what only hemo has, stands in [docs/differences.tsv](docs/differences.tsv), one row for each, with a tested reason.

| With nothing from Ghidra | Ghidra has | hemo has the same |
|---|---:|---:|
| Functions, and their C byte for byte | 21,741 | 20,362 |
| References from code and data | 246,373 | 245,965 |
| Data items | 25,948 | 25,376 |
| Texts | 1,986 | 1,982 |
| Relocations for the object files | 129,370 | 128,824 |

- **The decompiler itself is exact.** When it gets Ghidra's facts about the program in place of hemo's, the C of all 21,741 functions is equal.
- **1,100 of the other 1,379 functions come from one kind of label.** hemo sees that the handler of an exception is code and writes `LAB_`. The Ghidra project has data there, and `DAT_`. When these places count as data, the C of the 1,100 is equal too.
- **The files do their work.** With files from hemo alone, bustin-out-decomp puts the code of the game together again without one wrong byte, and finds the same 4,692 matching functions as with files from Ghidra.
- **An AI agent does as well with it.** Agents rewrote 53 functions of the game twice, once with each tool. With hemo 46 of them compiled to the bytes of the game and passed a review that did not know the tool. With Ghidra it was 46 too.
- **The instruction decoder was tested on more than Xbox code:** 2,847,982 instructions from 14 samples of 10 consoles are equal to Ghidra's, see [docs/research/consoles.md](docs/research/consoles.md). `hemo` reads only Xbox games.

## What it cannot do

- **Another game.** hemo does not find functions by itself. It starts from a list of where they begin (`symbols.txt`) and from tables that name the library functions ([games/bustinout](games/bustinout/README.md)). They exist for this one game only. Another Xbox game needs a way to make both first.
- **Another console.** The only file format is XBE, the one of the first Xbox.
- **Types of your own.** Function names come from `symbols.txt`. There is no file for prototypes, structures or comments yet.
- **Show anything in a window.** There is no user interface and no debugger. Use Ghidra for that.

## How it is checked

`dev` is the tool for work on this repo. Step 1 above builds it into `tools/bin` too.

```sh
tools/bin/dev check --list      # the names of the steps
tools/bin/dev check exact lint  # some of them
```

Some steps need only this repo:

| Step | What it shows |
|---|---|
| `check`, `lint` | The code compiles, and without warnings |
| `test`, `slot` | The tests pass. Four of them read other processors than x86, need an installed Ghidra 12.2 and say so |
| `exact` | No part of the decompiler that improves on Ghidra's C is switched on |
| `scripts` | Every script is written in Blood |
| `list` | `docs/differences.tsv` is well formed |
| `sdk-library` | Synthetic archive and COFF comparisons catch planted differences |

The others compare hemo with the reference: the game file and all that Ghidra says about it, in a folder `ref`. It is not in this repo, because it is made from the game. [docs/reference.tsv](docs/reference.tsv) has the size and the SHA-256 of each file. `dev reference make` makes the main part of it. It needs the game, a checkout of bustin-out-decomp, JDK 25, and Ghidra 12.2 with its [XBE loader](https://github.com/XboxDev/ghidra-xbe) and its [delinker](https://github.com/boricj/ghidra-delinker-extension). `dev settings` shows where dev looks for each of these, and a step without its data fails and names the file.

Most comparisons also plant an error and have to find it.

`dev sdk-library MANIFEST` checks local archives and COFF headers against 7-Zip and LLVM. See [SDK library checks](docs/research/prior-art.md#sdk-library-checks) for the manifest and tool requirements.

## What is where

| Folder | What it holds |
|---|---|
| `apps/hemo`, `pkg/commands` | The program and its commands |
| `pkg/xbe`, `pkg/listing`, `pkg/analysis`, `pkg/project` | From the game file to instructions, references, data and names |
| `pkg/program` | The facts about a program, and the way into the decompiler |
| `pkg/delink`, `pkg/labels` | Relocations, symbols and default names |
| `apps/check`, `apps/replay` and the other `apps` | The programs that compare with Ghidra |
| `apps/dev`, `tools` | The checks, and what makes the reference and the vendored code |
| `vendor` | Code from other projects, see below |
| `docs/research` | [Reports](docs/research/README.md) of what was measured on the way |

## Where it comes from

The decompiler is not ours. It is [bludra](https://github.com/flarialmc/bludra), a translation of Ghidra's decompiler into Blood. `vendor/bludra` is a changed copy of one version: [UPSTREAM](vendor/bludra/UPSTREAM) names the commit, and [LICENSE](vendor/bludra/LICENSE) and [NOTICE](vendor/bludra/NOTICE) are its own. `vendor/ghidra` has Ghidra's description of the x86 processor, with its [UPSTREAM](vendor/ghidra/UPSTREAM), [LICENSE](vendor/ghidra/LICENSE) and [NOTICE](vendor/ghidra/NOTICE). `vendor/kit` is a small library of the author of this repo.

The analysis, the names and the delinker were written for hemo after the rules of Ghidra 12.2, `ghidra-xbe` and `ghidra-delinker-extension`. The names of the Xbox libraries in `games/bustinout` were found with [XbSymbolDatabase](https://github.com/Cxbx-Reloaded/XbSymbolDatabase).

The game is not here. The tables, tests and reports hold names, addresses, hashes, short texts and some single instructions of it.

Hemolysis has nothing to do with the National Security Agency, Microsoft or Electronic Arts.
