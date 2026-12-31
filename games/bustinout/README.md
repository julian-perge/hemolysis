# Tables for Bustin' Out

What Ghidra knows about `default.xbe` from its own library files and tools, and what cannot be computed from the code. `pkg/names` reads the tables and joins them with `config/symbols.txt` of the decomp.

A script made them once, on 2026-12-30, from Ghidra's exported tables in `ref/`, a folder that git ignores. From now on, edit them by hand: one row for each fact, tabs between the columns, and the source of the fact in the last one.

| Table | Rows | What it holds | Made from |
|---|---:|---|---|
| `library.tsv` | 771 | Facts about functions and calls, see below | `ref/m0`. The names are from `ref/java-side/runs/rebuild1`, which is Ghidra before `symbols.txt` was applied |
| `xbsymdb.tsv` | 637 | Names that XbSymbolDatabase finds by the bytes of the code | `ref/xbe-delinker/loader/2-xbsdb`, without the rows of `1-loader` |
| `types.tsv` | 26 | The C types that `library.tsv` uses, with Ghidra's id | `ref/m0/program.txt` and `types.tsv` |

Kinds in `library.tsv`:

| Kind | Rows | Value |
|---|---:|---|
| `name` | 212 | A name from Function ID. The first one at an address is the primary name |
| `comment` | 192 | The comment above the function. `\n` is a line break and `\\` a backslash |
| `signature` | 37 | The C declaration without the function's name |
| `fixup` | 3 | The p-code in `x86win.cspec` that stands for a call of the function |
| `noreturn` | 3 | `-` |
| `call` | 324 | What the call at this address passes to a function like `printf`. `...` stands behind the fixed parameters |

- The project has 39 functions with a signature. The other two, 0x001BC8B0 and 0x0021E295, are thunks and get it from their target.
- Names do not start call fixups. `__chkstk` (0x0021F410) and `__EH_prolog` (0x00232464) have a fixup in `x86win.cspec`, but in the project they have none, so they have no row here.
- Where two names in `xbsymdb.tsv` have the same address, the first one is the primary name.
- `functions/__compar_fn_t` in `types.tsv` is the function type. `__compar_fn_t` is the pointer to it.

`fact_tables check` (`apps/fact-tables`) compares the result with Ghidra's.
