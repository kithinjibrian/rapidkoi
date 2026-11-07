#!/bin/sh
# Lists comments that name history or documents, which the code style rules
# out: they go stale while the code they sit on stays right. Exits 1 when
# any are found. Checks the given paths, or all of Rapidkoi's own code:
# Lugha, the built-in apps' Rust, and these scripts.
set -u
paths=${*:-src test guest/rust scripts}
# A comment is a line starting with //, /* or a doc comment's *, or the part
# of a line after //; in a shell script, a line starting with #. The
# patterns are searched only in that part.
# shellcheck disable=SC2086
find $paths -name target -prune -o \( -name '*.la' -o -name '*.rs' -o -name '*.sh' \) -type f -exec awk '
    {
        c = ""
        if (FILENAME ~ /\.sh$/) {
            if ($0 ~ /^[ \t]*#/ && FNR > 1) c = $0
        } else if ($0 ~ /^[ \t]*(\/\/|\/\*|\*)/) c = $0
        else if (index($0, "//") > 0) c = substr($0, index($0, "//"))
        if (c ~ /PRP-[0-9]|DECISION-[0-9]|[Ss]ession [0-9]|\(the owner|the owner\047s (call|words|choice|model|palette)|\.md([^a-z]|$)/) {
            print FILENAME ":" FNR ": " $0
            found = 1
        }
    }
    END { exit found }
' {} + | grep . && exit 1
exit 0
