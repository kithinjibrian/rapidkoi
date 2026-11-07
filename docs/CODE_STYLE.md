# Code Style — rapidkoi

Documentation rules for all of Rapidkoi's own code: the Lugha in `src/` and `test/`, the built-in apps' Rust in `guest/rust/`, and the shell scripts.
Read this before writing any function, type, or module.

Formatting is not a style choice: `lughac fmt` decides it for Lugha, `rustfmt` for Rust. Run it, and don't argue with it.

`./scripts/check-comments.sh` lists any comment that names history or a document, in all three.

Rapidkoi is a program, not a library: nothing is `public`. An item with no keyword is visible to the whole package, `test/` included; `public` only exposes it to other packages, and none import Rapidkoi. `private` marks a helper only its own module may use.

---

## What a comment is for

A comment says what the code can't: what an item is for, and why a line is the way it is. It is read long after the conversation that produced it, by someone who has only the code in front of them. So it stands on its own:

- **No history.** Never name a PRP, a decision, a session, or who asked for something. Git and the PRPs record how the code got here; the comment says why it is right now.
- **No documents.** Never point at a `.md` file. Documents are rewritten and the pointer goes stale. If a rule from a spec matters here, state the rule.
- **Full sentences.** Plain words, nothing dropped to save space. If it reads like a note to yourself, rewrite it.
- **Delete rather than repeat.** A comment that says what the next line already says is removed, not reworded.

---

## Doc comments (what this is)

Every function, method, struct, enum, interface and variant used outside its own module gets a `/** … */` doc comment. `lughac lsp` shows them on hover. Items used only inside their module get one only if their purpose isn't obvious.

Start with one sentence saying what the item is or does, from the caller's side. Add more only for what a caller needs to know:

- **Units**, every time: durations in milliseconds, sizes in pixels.
- **Errors:** for a `Result`, every `Err` variant and when it comes back.
- **Panics:** when misuse panics.
- **Surprises:** anything the name and type don't suggest.

`@param` and `@returns` are for when a parameter or result needs explaining beyond its name and type; most items need neither. An example only when how to call it isn't obvious.

    /** The message sent when the person saves. */

    /**
     * Reads the app's saved state.
     *
     * @returns the state and its version; `Err(Missing)` when nothing was
     *     saved yet, `Err(Unreadable)` when the file is damaged
     */

---

## Inline comments (why this is)

Inline `//` comments explain decisions, not code. Put the comment above the line it explains.

Comment when:
- a number appears whose value isn't self-explanatory,
- a kivuli or library API is used in a way that isn't obvious,
- a guard prevents a bug that isn't obvious,
- the code works around something missing upstream.

A workaround names what's missing and where: `// lughac has no X yet, so …`. That is how it's found and removed once the gap is fixed.

**Good:**

    // Opening Rapidkoi and closing it without doing anything would
    // otherwise wipe the session you could still restore.
    _ => older,

**Bad:**

    // An empty session never replaces one (the owner, session 186).
    _ => older,

The bad one says what the line does and who decided it; it never says why.

---

## Module headers

Every file starts with a doc comment saying what the module is responsible for, and what it isn't:

    /**
     * The current and previous sessions. The current session is the `open`
     * file, saved whenever it changes. At launch, the session that just ended
     * becomes the previous one, which the new tab's Restore can bring back.
     *
     * Doesn't decide what Restore does with the windows: that's `shell`.
     */

Don't list imports or importers: the imports and a search already say that, and a list goes stale.

---

## Pointing at other code

A comment may name another module or function when that's where the rest of the story lives: "Starting one again from saved state is `window.restarts`." Write it as an import would, in backticks: `` `window.tabs` ``, `` `saving.persist` ``. Never a file path.

Don't use pointers to list who calls what.

---

## Rust and scripts

The same rules, in each language's own form:

- **Rust:** `//!` is the module header, `///` a doc comment, `//` an inline comment. Point at Rust modules or Rapidkoi's modules by name in backticks.
- **Shell scripts:** a `#` header under the `#!` line says what the script does, where to run it from, and what to do after. Inline `#` comments say why, as `//` comments do.

---

## TODOs

Don't leave them. Work that isn't done is recorded where work is tracked, not in the code.

---

## Anti-patterns

1. **Describing the code.** The code is the description.
2. **History.** PRPs, decisions, sessions, "the owner".
3. **References to documents.** Any `.md` file.
4. **Stale comments.** Change the comment in the same edit as the code.
5. **Over-documenting.** Obvious helpers need no comment; most items need one sentence.
6. **Under-documenting the error contract.** Every `Result` names its `Err` variants; every panic on misuse is stated.
