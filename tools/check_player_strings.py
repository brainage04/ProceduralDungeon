#!/usr/bin/env python3
"""Fail when a player-facing string names a file, a config path or another internal detail.

    python3 tools/check_player_strings.py [--root DIR] [--self-test]

A player cannot act on `config/skyport_minigames/vote_sites.json`, and the path tells an attacker where the server keeps
its files. Every statement of the main sources that calls a text sink (`Component.literal`, `.text(`, `.name(`,
`sendFailure`, `disconnect`, ...) is searched for:

* a string literal holding a file name with an extension (`.json`, `.toml`, `.yml`, `.properties`, `.nbt`, `.jar`, `.log`,
  `.java`), a `config/` path, a stack-trace line, an exception class name or a fully qualified class name;
* a constant whose value is such a path (`static final String FILE = "config/x.json"`), used inside the statement.

Language files (`assets/*/lang/*.json`) are searched the same way, value by value.

Operator feedback may name a path. Put the comment `operator-only` on a line of the statement, after checking that only
operators see it. This is a lexical guard, not a flow analysis: text assembled in a helper far from its sink is not seen.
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
    + r'|(?<![\w/])config/'
    + r'|\bat [A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)+\('
    + r'|\b[A-Za-z]*Exception\b'
    + r'|\b(?:io|net|com|org|java|javax)\.[a-z][a-z0-9_]*(?:\.[A-Za-z_$][\w$]*){2,}\b')
PATH_VALUE = re.compile(r'^' + r'(?:.*/)?' + r'[\w.-]*\.(?:json|toml|ya?ml|properties|nbt|jar|log)$|(?:^|/)config/')
CONSTANT = re.compile(r'\bString\s+([A-Z][A-Z0-9_]*)\s*=\s*"((?:[^"\\\n]|\\.)*)"\s*;')
SINK = re.compile(
    r'Component\s*\.\s*(?:literal|translatable)\s*\('
    r'|\.\s*(?:text|name|lore|line|actionBar|title|subtitle)\s*\('
    r'|\b(?:sendSystemMessage|sendFailure|sendSuccess|sendMessage|disconnect|displayClientMessage)\s*\(')
LITERAL = re.compile(r'"((?:[^"\\\n]|\\.)*)"')
OPERATOR_ONLY = 'operator-only'


def statement(text, start):
    """The source text from `start` to the `;` that ends the statement, skipping strings and comments."""
    depth, i = 0, start
    while i < len(text):
        c = text[i]
        if c == '"':
            i += 1
            while i < len(text) and text[i] != '"':
                i += 2 if text[i] == '\\' else 1
        elif text.startswith('//', i):
            i = text.find('\n', i)
            if i < 0:
                break
        elif c in '({[':
            depth += 1
        elif c in ')}]':
            depth -= 1
            if depth < 0:
                break
        elif c == ';' and depth <= 0:
            return text[start:i + 1]
        i += 1
    return text[start:i]


def source_findings(path, text, constants):
    found = []
    for sink in SINK.finditer(text):
        body = statement(text, sink.start())
        rest_of_line = text[sink.start() + len(body):].split('\n', 1)[0]
        if OPERATOR_ONLY in body or OPERATOR_ONLY in rest_of_line:
            continue
        line = text.count('\n', 0, sink.start()) + 1
        for literal in LITERAL.findall(body):
            if INTERNAL.search(literal):
                found.append((path, line, f'"{literal[:100]}"'))
        for name in constants:
            if re.search(r'(?<![\w.])(?:[A-Z]\w*\.)?' + name + r'\b(?!\s*=)', LITERAL.sub('""', body)):
                found.append((path, line, f'{name} = "{constants[name]}"'))
    return list(dict.fromkeys(found))


def lang_findings(path):
    try:
        values = json.loads(path.read_text(encoding='utf-8'))
    except ValueError:
        return []
    return [(path, 0, f'{key}: {value[:100]}') for key, value in values.items()
            if isinstance(value, str) and INTERNAL.search(value)]


def scan(root):
    sources = [p for p in root.rglob('*.java')
               if '/src/main/' in p.as_posix() and '/build/' not in p.as_posix()]
    texts = {p: p.read_text(encoding='utf-8', errors='replace') for p in sources}
    constants = {}
    for text in texts.values():
        for name, value in CONSTANT.findall(text):
            if PATH_VALUE.search(value):
                constants[name] = value
    found = []
    for path, text in texts.items():
        found += source_findings(path, text, constants)
    for path in root.rglob('lang/*.json'):
        if '/build/' not in path.as_posix() and '/src/main/' in path.as_posix():
            found += lang_findings(path)
    return found


def self_test():
    with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parent) as tmp:
        root = Path(tmp)
        main = root / 'x' / 'src' / 'main' / 'java'
        main.mkdir(parents=True)
        (main / 'A.java').write_text('''
class A {
    static final String FILE = "config/mod/sites.json";
    void bad(Menu m) {
        m.set(1, Icon.of(X).name("Sites").text("Add them in " + FILE + "."));
        player.sendSystemMessage(Component.literal("Could not read vote_sites.json"));
        player.sendFailure(Component.literal("Failed: NullPointerException at a.b.C.d(C.java:1)"));
        player.sendSystemMessage(Component.literal("Edit config/mod.toml"));
    }
    void ok(Menu m) {
        m.set(1, Icon.of(X).name("Sites").text("This server lists no vote sites yet."));
        player.sendSystemMessage(Component.literal("Dates look like dd/MM/yyyy")); 
        LOGGER.info("Missing " + FILE);
        source.sendFailure(Component.literal("Edit " + FILE)); // operator-only: the command needs permission level 2
    }
}
''')
        lang = root / 'x' / 'src' / 'main' / 'resources' / 'assets' / 'm' / 'lang'
        lang.mkdir(parents=True)
        (lang / 'en_us.json').write_text('{"a": "See config/x.json", "b": "Fine"}')
        found = scan(root)
        lines = sorted(f[1] for f in found if f[0].suffix == '.java')
        assert lines == [5, 6, 7, 8], found
        assert len([f for f in found if f[0].suffix == '.json']) == 1, found
    print('check_player_strings self-test: ok')


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--root', type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument('--self-test', action='store_true')
    args = parser.parse_args()
    if args.self_test:
        self_test()
    found = scan(args.root)
    for path, line, what in found:
        print(f'{path.relative_to(args.root)}:{line}: player-facing text names an internal detail: {what}')
    if found:
        print(f'{len(found)} finding(s). Rewrite the text for a player, or mark an operator-only line with "{OPERATOR_ONLY}".')
        sys.exit(1)
    print('check_player_strings: no internal detail in player-facing text')


if __name__ == '__main__':
    main()
