# Research reports

What was measured before and while hemo was built, in December 2026. The reports are dated, and later work has moved on: [the README](../../README.md) has the numbers of today.

| Report | Question |
|---|---|
| [blood-fit.md](blood-fit.md) | Can Blood hold the graphs of a decompiler? |
| [blood-size.md](blood-size.md) | Does the Blood compiler cope with 200,000 lines? |
| [prior-art.md](prior-art.md) | Which other ports of Ghidra's decompiler are there, and how exact are they? |
| [bludra.md](bludra.md) | How exact is bludra, and what does it need to know about a program? |
| [java-side.md](java-side.md) | What do Ghidra's analyzers find in this game, and what does it take to find it without them? |
| [xbe-delinker.md](xbe-delinker.md) | What do the XBE loader and the delinker do? |
| [consoles.md](consoles.md) | Does the instruction decoder also work for other consoles? |

The reports use these words:

- **M0 to M5** are the stages of the work: reference, instructions, decompiler, analysis, delinker, commands. A letter with a number, such as C5 or J8, is one piece of work.
- **`ref/`** is a folder that git ignores. It holds the game file and what Ghidra said about it, so the logs that a report names are not here.
- **The project** is the Ghidra project of [bustin-out-decomp](https://github.com/julian-perge/bustin-out-decomp), and **the decomp** is that repo.
- **Prototypes** are scripts that were written to find something out. The product does not contain them.
