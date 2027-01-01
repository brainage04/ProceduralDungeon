#!/usr/bin/env bash
# Replaces inline fully-qualified type names with imports, over the whole tree, and checks that none
# that could be imported are left. Uses javac's own parser (tools/fqn/InlineFqn.java), so it needs a
# JDK and nothing else; there is no type attribution and no classpath.
#
#   tools/fqn-imports.sh --write     rewrite every source set (idempotent: a second run changes nothing)
#   tools/fqn-imports.sh --check     report clash-free inline FQNs and exit 1 (the strict-mode gate)
#   tools/fqn-imports.sh --self-test prove the check fires and the rewrite is idempotent
#
# A fully-qualified name is kept when importing it would change what its simple name means in that
# file: another type already has that name there, two inline names share it, or a variable shadows it.
# Both modes list those as FQN_KEPT / "kept" lines with the reason. See README "Inline type names".
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
case "${1:-}" in
    --write | --check | --self-test) ;;
    -h | --help)
        sed -n '2,13p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
        exit 0
        ;;
    *)
        echo 'usage: tools/fqn-imports.sh --write|--check|--self-test' >&2
        exit 2
        ;;
esac
java=${FQN_JAVA:-}
javac=${FQN_JAVAC:-}
if [[ -z $java && -n ${JAVA_HOME:-} ]]; then java=$JAVA_HOME/bin/java; fi
if [[ -z $javac && -n ${JAVA_HOME:-} ]]; then javac=$JAVA_HOME/bin/javac; fi
java=${java:-java}
javac=${javac:-javac}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
"$javac" -nowarn -d "$work" "$root/tools/fqn/InlineFqn.java"
cd "$root"
set +e
"$java" -cp "$work" InlineFqn "$@"
code=$?
set -e
exit "$code"
