#!/usr/bin/env python3
"""Fail when a player-facing string names a file, a config path or another internal detail.

    python3 tools/check_player_strings.py [--root DIR] [--self-test]

A player cannot act on `config/skyport_minigames/vote_sites.json`, and the path tells an attacker where the server keeps
its files. The check reads the main sources (`src/main/java`) and language files (`src/main/resources/assets/*/lang`)
and reports, per statement:

* a string literal that holds a file name with an extension (`.json`, `.toml`, `.yml`, `.properties`, `.nbt`, `.jar`,
  `.log`, `.java`), a `config/` path, a stack-trace line, an exception class name or a fully qualified class name
  (`net.minecraft.world.X`), when the literal is prose (it holds a space) or sits in a text call (`Component.literal`,
  `.text(`, `.name(`, `Msg.`, `Say.`, `sendFailure`, `disconnect`, ...). Logging calls and `throw` statements without a
  text call are skipped unless they throw an exception whose message reaches players (`MatchException`, `SettingsException`, ...), resource ids without a space are skipped;
* a constant whose value is such a path (`String FILE = "config/x.json"`, `Path DIR = Path.of("config", ...)`) used inside a
  text call.

Operator feedback may name a path. Put the comment `operator-only` on a line of the statement or on the line above it,
after checking that only operators see it. This is a lexical guard, not a flow analysis: text assembled in a helper far
from its sink is not seen.
"""
import argparse
import json
import re
import sys
import tempfile
from pathlib import Path

FILE_NAME = r'\b[\w-]+\.(?:json|toml|ya?ml|properties|nbt|jar|log|java|class)\b'
INTERNAL = re.compile(
    FILE_NAME
    + r'|(?<![\w-])config/'
    + r'|\bat [A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)+\('
    + r'|\b[A-Za-z]*Exception\b'
    + r'|\b(?:io|net|com|org|java|javax)\.[a-z][a-z0-9_]*(?:\.[A-Za-z_$][\w$]*)+\b')
PATH_VALUE = re.compile(r'(?:^|/)[\w.-]*\.(?:json|toml|ya?ml|properties|nbt|jar|log)$|(?:^|/)config(?:/|$)')
STRING_CONSTANT = re.compile(r'\bString\s+([A-Z][A-Z0-9_]*)\s*=\s*"((?:[^"\\\n]|\\.)*)"\s*;')
PATH_CONSTANT = re.compile(
    r'\b(?:Path|File)\s+([A-Z][A-Z0-9_]*)\s*=\s*(?:Path\.of|Paths\.get|new\s+File)\s*\(([^;]*)\)\s*;')
TEXT_CALL = re.compile(
    r'Component\s*\.\s*(?:literal|translatable|empty)\s*\('
    r'|\b(?:Msg|Say)\s*\.\s*\w+\s*\('
    r'|\.\s*(?:text|name|lore|line|actionBar|title|subtitle|message|feedback'
    r'|identityName|wrapped|value|flag|positive|negative|state|blocked|selected|selection|action|refusal)\s*\('
    r'|\b(?:sendSystemMessage|sendFailure|sendSuccess|sendMessage|disconnect|displayClientMessage)\s*\(')
SKIPPED_STATEMENT = re.compile(r'^\s*(?:(?:\w+\.)*(?:LOGGER|LOG|log|logger)\s*\.|assert\b|import\b|package\b)')
LEADING_ANNOTATIONS = re.compile(r'^\s*(?:@\w+(?:\s*\([^)]*\))?\s*)+')
LITERAL = re.compile(r'"""(.*?)"""|"((?:[^"\\\n]|\\.)*)"|\'(?:[^\'\\\n]|\\.)\'', re.S)
PLAYER_EXCEPTION = re.compile(r'\bnew\s+\w*(?:MatchException|SettingsException|ArenaException|CommandSyntaxException|CommandExceptionType)\b')
OPERATOR_ONLY = 'operator-only'
LANG_DIR = ('src', 'main', 'resources', 'assets')


def skip_literal(text, i):
    """Index just after the string, text block or character literal that starts at `i`."""
    if text.startswith('"""', i):
        end = text.find('"""', i + 3)
        return len(text) if end < 0 else end + 3
    quote = text[i]
    end = i + 1
    while end < len(text) and text[end] != quote and text[end] != '\n':
        end += 2 if text[end] == '\\' else 1
    return end + 1


def join_concatenations(text):
    """`"a" + "b"` on one line becomes one literal of the same length, so offsets and lines stay."""
    return re.sub(r'"([ \t]*\+[ \t]*)"', lambda m: '\x01' * (len(m.group(1)) + 2), text)


def mask_comments(text):
    """The text with every comment blanked (newlines kept), and the operator-only marker lines: {line: stands_alone}."""
    out, marked = [], {}
    i, line = 0, 1
    while i < len(text):
        two = text[i:i + 2]
        if text.startswith('"""', i) or text[i] in '"\'':
            end = skip_literal(text, i)
        elif two == '//':
            end = text.find('\n', i)
            end = len(text) if end < 0 else end
            if OPERATOR_ONLY in text[i:end]:
                marked[line] = not ''.join(out).rsplit('\n', 1)[-1].strip()
            out.append(' ' * (end - i))
            i = end
            continue
        elif two == '/*':
            end = text.find('*/', i + 2)
            end = len(text) if end < 0 else end + 2
            if OPERATOR_ONLY in text[i:end]:
                last = line + text.count('\n', i, end)
                marked[last] = not ''.join(out).rsplit('\n', 1)[-1].strip() and not text[end:].split('\n', 1)[0].strip()
            out.append(''.join('\n' if c == '\n' else ' ' for c in text[i:end]))
            line += text.count('\n', i, end)
            i = end
            continue
        else:
            end = i + 1
        chunk = text[i:end]
        out.append(chunk)
        line += chunk.count('\n')
        i = end
    return ''.join(out), marked


def chunks(text):
    """The statements of the masked text as (start, end): split at `;`, `{` and `}` outside literals."""
    start, i = 0, 0
    while i < len(text):
        c = text[i]
        if text.startswith('"""', i) or c in '"\'':
            i = skip_literal(text, i)
            continue
        if c in ';{}':
            if text[start:i].strip():
                yield start, i + 1
            start = i + 1
        i += 1
    if text[start:].strip():
        yield start, len(text)


def source_findings(path, raw, constants):
    """`constants` maps a class name to its path constants, an unqualified name counts only inside its own class."""
    text, marked = mask_comments(raw)
    text = join_concatenations(text)
    found = []
    for begin, end in chunks(text):
        body = text[begin:end]
        first = text.count('\n', 0, begin + len(body) - len(body.lstrip())) + 1
        last = text.count('\n', 0, end) + 1
        body = LEADING_ANNOTATIONS.sub(lambda m: ' ' * len(m.group(0)), body)
        text_call = TEXT_CALL.search(body)
        if SKIPPED_STATEMENT.match(body):
            continue
        if any(first <= line <= last or (line == first - 1 and alone) for line, alone in marked.items()):
            continue
        if not text_call and re.match(r'\s*throw\b', body):
            if not PLAYER_EXCEPTION.search(body):
                continue
            text_call = PLAYER_EXCEPTION.search(body)
        for match in LITERAL.finditer(body):
            literal = match.group(1) if match.group(1) is not None else match.group(2)
            if literal is None:
                continue
            if INTERNAL.search(literal) and (text_call or ' ' in literal):
                found.append((path, text.count('\n', 0, begin + match.start()) + 1, f'"{literal[:100]}"'))
        if text_call:
            stripped = LITERAL.sub('""', body)
            for owner, names in constants.items():
                for name, value in names.items():
                    qualified = r'(?<![\w.])' + re.escape(owner) + r'\.'
                    local = r'(?:' + qualified + r'|(?<![\w.]))' if owner == path.stem else qualified
                    if re.search(local + name + r'\b(?!\s*=)', stripped):
                        found.append((path, text.count('\n', 0, begin + text_call.start()) + 1, f'{name} = "{value}"'))
    return list(dict.fromkeys(found))


def lang_findings(path):
    try:
        values = json.loads(path.read_text(encoding='utf-8'))
    except ValueError:
        return []
    return [(path, 0, f'{key}: {value[:100]}') for key, value in values.items()
            if isinstance(value, str) and INTERNAL.search(value)]


def main_files(root, suffix):
    for path in root.rglob(suffix):
        parts = path.relative_to(root).parts
        if any(part.startswith('.') or part in ('build', 'tools') for part in parts[:-1]):
            continue
        if any(parts[i:i + 2] == ('src', 'main') for i in range(len(parts) - 1)):
            yield path


def scan(root):
    texts = {p: p.read_text(encoding='utf-8', errors='replace') for p in main_files(root, '*.java')}
    constants = {}
    for path, text in texts.items():
        masked = join_concatenations(mask_comments(text)[0])
        own = constants.setdefault(path.stem, {})
        for name, value in STRING_CONSTANT.findall(masked):
            if PATH_VALUE.search(value):
                own[name] = value
        for name, arguments in PATH_CONSTANT.findall(masked):
            value = '/'.join(a or b for a, b in re.findall(r'"((?:[^"\\\n]|\\.)*)"|(\w+)', arguments) if a)
            value = value.replace('//', '/').lstrip('./')
            if PATH_VALUE.search(value):
                own[name] = value
    found = []
    for path, text in texts.items():
        found += source_findings(path, text, constants)
    for path in main_files(root, '*.json'):
        if path.parent.name == 'lang' and 'assets' in path.parts:
            found += lang_findings(path)
    return found


SELF_TEST_SOURCE = '''
class A {
    static final String FILE = "config/mod/sites.json";
    static final Path DIR = Path.of("config", "mod");
    static final Path HOME = Path.of("./config/home.toml");
    static final Path SECOND = Path.of("mods", "sub", "thing.toml");
    void bad(Menu m) {
        m.set(1, Icon.of(X).name("Sites").text("Add them in " + FILE + ".")); // expect
        player.sendSystemMessage(Component.literal("Could not read vote_sites.json")); // expect
        player.sendFailure(Component.literal("Failed: NullPointerException at a.b.C.d(C.java:1)")); // expect
        player.sendSystemMessage(Component.literal("Edit config/mod.toml")); // expect
        Say.to(player, "Edit ./config/mod.toml now"); // expect
        player.sendSystemMessage(Component.literal("Edit " + DIR)); // expect
        // expect-next
        player.sendSystemMessage(Component.literal(\"\"\"
                Text block with java.util.List in it\"\"\"));
        String line = "Could not load net.minecraft.world.Thing"; // expect
        char quote = '"'; String after = "Edit config/charlit.json"; // expect
        source.sendFailure(Component.literal("Edit " + FILE)); // operator-only: level 2
        source.sendFailure(Component.literal("Edit config/after.json")); // expect
        icon.value("Path", "config/x.json"); // expect
        source.sendFailure(Component.literal("Edit " + "config/split.json")); // expect
        source.sendSystemMessage(Component.empty().append(Component.literal("Edit " + SECOND))); // expect
        throw new MatchException("Map file config/maps/x.nbt is missing"); // expect
        @Deprecated String prose = "Edit config/ann.json please"; // expect
        source.sendFailure(Component.literal("Edit " + A.FILE)); // expect
        @Deprecated String viaAnnotation = Component.literal("Edit config/a.json").getString(); // expect
    }
    void ok(Menu m) {
        m.set(1, Icon.of(X).name("Sites").text("This server lists no vote sites yet."));
        player.sendSystemMessage(Component.literal("Dates look like dd/MM/yyyy"));
        LOGGER.info("Missing config/x.json for " + FILE + " " + player.name());
        // operator-only: shown to operators
        source.sendSystemMessage(
                Component.literal("Edit " + FILE));
        run(() -> {
            // operator-only: nested
            source.sendFailure(Component.literal("Edit config/x.json"));
        });
        // player.sendFailure(Component.literal("Edit config/commented.json"));
        throw new IllegalStateException("Bad file config/x.json in the pack");
    }
}
'''


def self_test():
    with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parent) as tmp:
        root = Path(tmp)
        main = root / 'x' / 'src' / 'main' / 'java'
        main.mkdir(parents=True)
        (main / 'A.java').write_text(SELF_TEST_SOURCE)
        ignored = root / '.gradle' / 'x' / 'src' / 'main' / 'java'
        ignored.mkdir(parents=True)
        (ignored / 'B.java').write_text('class B { void f() { p.sendFailure(Component.literal("a config/x.json")); } }')
        lang = root / 'x' / 'src' / 'main' / 'resources' / 'assets' / 'm' / 'lang'
        lang.mkdir(parents=True)
        (lang / 'en_us.json').write_text('{"a": "See config/x.json", "b": "Fine"}')
        found = scan(root)
        lines = sorted({f[1] for f in found if f[0].suffix == '.java'})
        rows = SELF_TEST_SOURCE.split('\n')
        expected = [n + (1 if row.strip() == '// expect-next' else 0) for n, row in enumerate(rows, 1)
                    if row.rstrip().endswith('// expect') or row.strip() == '// expect-next']
        assert lines == expected, (lines, expected, found)
        assert not any('.gradle' in f[0].parts for f in found), found
        assert len([f for f in found if f[0].suffix == '.json']) == 1, found
    print('check_player_strings self-test: ok')


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--root', type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument('--self-test', action='store_true')
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return
    found = scan(args.root)
    for path, line, what in found:
        print(f'{path.relative_to(args.root)}:{line}: player-facing text names an internal detail: {what}')
    if found:
        print(f'{len(found)} finding(s). Rewrite the text for a player, or mark an operator-only line with "{OPERATOR_ONLY}".')
        sys.exit(1)
    print('check_player_strings: no internal detail in player-facing text')


if __name__ == '__main__':
    main()
