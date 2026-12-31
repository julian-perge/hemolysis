# Package candidates

Code of this workspace that could be a Blood package of its own. None of it is published as one.

| Package | What it does | Depends on | State |
|---|---|---|---|
| `pkg/xbe` | Reads Xbox executables: header, certificate, sections, kernel imports, TLS, `.XTLID`, structures. Damaged files give an error that names the field | nothing | Equal to Ghidra's loader on 4 files |
| `pkg/memory` | The memory of the computer, and how busy its processors are. `std` has no call for either | C functions of Windows and macOS | In use by `slot` and `dev`. No Linux |
| `tools/slot` | Runs a limited number of heavy jobs at the same time, for all programs of a user. Its log says if a job waits, works or hangs | `pkg/memory`, `vendor/kit`, and `pkg/settings` for one number | In use. Without the settings of this repo it needs an option for that number |
| `pkg/differences` | Compares two tables, and accepts only the differences that a list names with a reason. A listed row that no longer differs is an error too | nothing | In use. The layouts of our tables are in it and would have to become an input |
| `pkg/listing` with `sleigh` and `langs` of `vendor/bludra` | Decodes instructions of any processor that Ghidra has a language file for, with Ghidra's text, p-code, flow and operands | Ghidra's `.sla` files | Equal to Ghidra on 16 languages. Most of it is bludra's code, so upstream comes first |
| `pkg/delink` with `pkg/labels` | Makes the relocations and symbols of a linked x86 program, so that it can be cut into object files again. `labels` gives each address the name that Ghidra would show | `pkg/listing`, and the types of `pkg/program` and `pkg/analysis` | Byte for byte Ghidra's tables when it gets Ghidra's facts. The types would have to move first |
| `apps/dev/private.blood` | Searches what a push adds to a remote for private words, also in programs and packed files | `vendor/kit`, `regex` | One file, in use by `dev private` and the pre-push hook |

These were looked at and stay here:

- `pkg/program`, `pkg/analysis`, `pkg/names` and `pkg/project` are hemo itself. Each needs the types of the others.
- `pkg/commands/mcp` turns the table of hemo's commands into MCP tools. Blood's own package `mcp` has the part that others can use.
- `apps/replay` asks hemo the recorded questions about one game. Its idea is general, its code is not.
- `pkg/settings` and the rest of `apps` are about this repo.
