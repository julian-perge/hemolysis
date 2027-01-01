# Hemolysis

`hemo` is a headless decompiler in Blood. [README.md](README.md) says what it does, how to build it and what is where. This file has the rules for a change, for agents and people alike.

## A change, from start to end

1. Work on a branch. A new clone or worktree runs `blood run dev.main -- build` once, because git ignores `tools/bin/`. Later `tools/bin/dev build` does the same.
2. Run the steps that need only this repo: `tools/bin/dev check check lint test slot exact scripts list`. Without an installed Ghidra 12.2 four tests of `test` fail and name it.
3. With the reference in `ref/`, run all steps: `tools/bin/dev check`. `tools/bin/dev check --list` names them, and `tools/bin/dev settings` shows where each input is expected. Without the reference, say in the pull request which steps did not run.
4. Open a pull request. Somebody who did not write the change runs its checks again on exactly that commit and plants an error to see them fail. After that it is merged.

## Rules and what enforces them

| Rule | Enforced by |
|---|---|
| What hemo makes equals Ghidra, or the difference stands in `docs/differences.tsv` with a reason and evidence | The comparisons of `dev check`. A row that is missing, and a row that is no longer true, both fail. `tools/bin/check --help` has the formats |
| Nothing is filtered out before a comparison | Partly text: `dev check` notices a column that is no longer compared only where a planted error or a test needs it. It does not notice when `facts` leaves out `varargs` of the functions, for example |
| The count of identical answers does not fall. The one exception is a gain: hemo proves more than Ghidra shows, and each lost row is listed with that proof | The step `facts` stops below the two limits in `apps/fact-tables/handlers.blood`. That a lower limit is a proven gain is text only: the reviewer decides |
| A check is never loosened to get a pass | Text only. Most comparisons plant an error and have to find it, which shows a check that sees nothing |
| A new check is a step of `dev check`, one line in `apps/dev/steps.blood` | Text only |
| Scripts are Blood. Scripts that run inside Ghidra are Java | The step `scripts`, for files that end in `.sh`, `.awk` or `.py`: one outside `proto/` needs a line with its reason in `apps/dev/scripts.blood`. For other languages it is text only |
| `vendor/bludra`, `vendor/ghidra` and `pkg/builtin/files.blood` are made, never edited | The step `vendor`. `dev vendor bludra` and `dev vendor ghidra` make them |
| The decompiler does what Ghidra does, also where it could do better | The step `exact` |
| Everything runs on macOS and on Windows, and no path of one computer stands in code | The `test` step runs a tool from a copied folder. The `relink` step runs the staged compiler on each system. Paths belong in `pkg/settings`, by review |
| A cache interruption failure says which observation failed | The `cache` step reports the writer status, output and cache files separately. The `test` step checks that a cache file alone cannot report a writer exit |
| A heavy job (Ghidra, a whole comparison, a large build) takes a place first | `dev check` does it by itself. By hand: `tools/bin/slot heavy COMMAND` |
| A source file is changed with an edit tool, not with a heredoc or `sed -i`, and `blood check` runs after each group of edits | Text only in this repo |
| Nothing private of the owner is published. This row is for the owner's checkout only, because the search needs a list of private words that is not in this repo, and refuses without it | The `pre-push` hook that `dev private install` writes. The text of an issue or a pull request goes through `dev private text FILE` first, and that is text only |

When a rule is broken a second time and only text enforces it, it gets a check.
