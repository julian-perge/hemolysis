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

## Lesson from mosura that the plan keeps

Its own rule is "port, don't reinvent", and compare the exact intermediate state instead of a similarity score (read, its rules for agents). The numbers above show what the other way costs: after 184,816 lines, 1 function in 10 has the same tokens.
