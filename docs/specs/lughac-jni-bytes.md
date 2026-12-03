# lughac request: byte arrays across `--jni`

From Rapidkoi, DECISION-116 (PRP-087's discovery). For a Lugha session in `../lugha`, under Lugha's own CLAUDE.md and milestone process. Rapidkoi never builds or installs `lughac` itself; the owner does.

## What Rapidkoi needs

Rapidkoi for Android is Kotlin over a Lugha library built with `lughac build --shared --jni app.rapidkoi.core.Core` (milestones 286, 300, 303, 305). An app's screen names pictures (`asset:NAME` from its bundle, its icon, and later `blob:` and http pictures), whose bytes core holds and checks. Kotlin draws them, so it needs the bytes.

Today an export's parameters and results are numbers, `bool`, `char`, strings and handles (held values and scopes included). Anything else is E0487 (checked: the v18 specification, "Called from Kotlin or Java", lughac 0.18.34). So bytes can't cross: only as base64 inside a string, or through a file, and both work around the door rather than fix it.

Later, Android needs the same for an app's files (the person's file an app opens, a file it saves) and for blobs.

## What to add

- **`u8[]` as a parameter or result of an export, under `--jni`:** Java's `byte[]`, Kotlin's `ByteArray`. Bytes are copied in on the call and out on the return (`GetByteArrayRegion`, `NewByteArray` and `SetByteArrayRegion`), so neither side keeps the other's memory. Java's `byte` is signed; the bits are the same.
- **`Option<u8[]>`:** a nullable `byte[]` (`ByteArray?`), `null` for `None`, as `Option<string>` is for strings. A `null` passed where the export takes `u8[]` throws `NullPointerException`, as for a string.
- **The C header (`--shared` without `--jni`):** whatever Lugha prefers for C, for example a pointer and a length in, and a buffer the library allocates and C frees with a function the library exports out. Rapidkoi needs only the JNI door.
- **Large arrays:** a picture is at most a few MB (Rapidkoi caps them). If Lugha caps an array crossing the door, a cap of at least 64 MB would serve.

The names and the details are Lugha's to decide.

## How Rapidkoi will use it

- **Pictures (after PRP-087):** the screen's JSON names each picture by number, and Kotlin asks for its bytes with `Core.picture(app, n): ByteArray?`, decoding PNG, JPEG, WebP and GIF with Android's own decoder, and SVG through the bridge.
- **Files and blobs on Android**, in later PRPs.

## What Rapidkoi does until then

The phone draws everything but pictures (PRP-087): an empty box of the picture's size where one goes, as on the desktop while a picture loads. Pictures are their own PRP once a lughac release has this.
