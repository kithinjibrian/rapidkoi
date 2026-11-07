# Lugha request: putting a file in place only if nothing is there

From Rapidkoi, DECISION-103. For a Lugha session in `../lugha`, under Lugha's own CLAUDE.md and milestone process. Rapidkoi never builds or installs `lughac` itself; the owner does.

## What Rapidkoi needs

`rapidkoi keygen` writes a publisher's secret key, and must never replace one that's there: losing it means the app's users can't follow the publisher to a new key. Today it checks `fs.exists(path)`, writes the key to a temporary file beside it, and `fs.rename`s that into place. `fs.rename` replaces whatever is at the destination (`rename(2)`), so a key written at `path` between the check and the rename is lost. `std.fs` has no way to put a file in place only if nothing is there (checked: `../lugha/src/std/fs.la`, lughac 0.1.0: `rename`, `create`, `open`, `append`, no exclusive create, no link, no no-replace rename).

## What to add

Either of these would do; the name and errors are Lugha's to decide.

```
fs.rename_new(from, to): Result<(), string>
```

- Moves `from` to `to` only when nothing is at `to`, atomically (`renameat2(2)` with `RENAME_NOREPLACE`, or `link(2)` then `unlink(2)` where that's missing).
- `Err("file exists")` (or the system's `EEXIST` message) when something is at `to`, leaving both as they were.

```
fs.create_new(path, mode): Result<File, string>
```

- Creates `path` only when nothing is there, with `mode` (`open(2)` with `O_CREAT | O_EXCL`), so the file is never readable by others even for a moment.
- `Err` with the system's message when something is there.

## How Rapidkoi will use it

`keygen` renames its temporary file into place with `rename_new` (or writes the key with `create_new(path, 0o600)` directly), and reports `Exists` when it fails because a key is there. The `fs.exists` check stays as the early, friendly refusal.

## What Rapidkoi does until then

The check and the rename stay, with the gap between them recorded in DECISION-103. The temporary file's name is random, so a file already beside the key is never written through.
