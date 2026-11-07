#!/bin/sh
# Lists comments that name history or documents, which docs/CODE_STYLE.md
# rules out: they go stale while the code they sit on stays right.
# Exits 1 when any are found. Checks the given paths, or src and test.
set -u
paths=${*:-src test}
# A comment is a line starting with //, /* or a doc comment's *, or the part
# of a line after //. The patterns are searched only in that part.
# shellcheck disable=SC2086
find $paths -name '*.la' -exec awk '
    {
        c = ""
        if ($0 ~ /^[ \t]*(\/\/|\/\*|\*)/) c = $0
        else if (index($0, "//") > 0) c = substr($0, index($0, "//"))
        if (c ~ /PRP-[0-9]|DECISION-[0-9]|[Ss]ession [0-9]|\(the owner|the owner\047s (call|words|choice|model|palette)|\.md([^a-z]|$)/) {
            print FILENAME ":" FNR ": " $0
            found = 1
        }
    }
    END { exit found }
' {} + | grep . && exit 1
exit 0
