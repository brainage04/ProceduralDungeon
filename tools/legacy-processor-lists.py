#!/usr/bin/env python3
"""Maps the processor-list ids of earlier PD releases to the template lists that replace them.

tools/legacy-processor-lists.py . SOURCE...   SOURCE: name=path/to.jar or name=git:<sha> (bare PD repo)

Reads the template pools of every SOURCE (the PD jar of each release that ran live) and of this tree's
generated data. An old id maps to the current processor lists of the pool elements that named it, matched
by (pool file, element location, variant); ids this tree already generates need nothing. New mappings are
added to common/src/main/resources/procedural_dungeon/legacy_processor_lists.json, which datagen reads; run
datagen afterwards. Prints every id it cannot map and exits 1 (writing nothing) if there is one.
"""
import collections
import json
import os
import subprocess
import sys
import zipfile

REPO = os.path.expanduser("~/agent-work/repos/ProceduralDungeon.git")
GEN = "common/src/main/generated/"
POOL = "data/procedural_dungeon/worldgen/template_pool/"
LIST = "data/procedural_dungeon/worldgen/processor_list/"


def files_from_jar(path):
    with zipfile.ZipFile(path) as z:
        for n in z.namelist():
            if n.startswith(POOL) or n.startswith(LIST):
                yield n, z.read(n)


def files_from_git(sha, repo=REPO):
    names = subprocess.run(["git", "-C", repo, "ls-tree", "-r", "--name-only", sha, GEN + "data/procedural_dungeon/worldgen/"],
                           check=True, capture_output=True, text=True).stdout.split()
    names = [n for n in names if n.startswith(GEN + POOL) or n.startswith(GEN + LIST)]
    proc = subprocess.run(["git", "-C", repo, "cat-file", "--batch"], input="".join(f"{sha}:{n}\n" for n in names).encode(),
                          check=True, capture_output=True)
    out, at = proc.stdout, 0
    for n in names:
        header_end = out.index(b"\n", at)
        size = int(out[at:header_end].split()[2])
        yield n[len(GEN):], out[header_end + 1:header_end + 1 + size]
        at = header_end + 1 + size + 1


def files_from_tree(root):
    for base in (POOL, LIST):
        top = os.path.join(root, GEN, base)
        for d, _, fs in os.walk(top):
            for f in fs:
                p = os.path.join(d, f)
                with open(p, "rb") as h:
                    yield os.path.relpath(p, os.path.join(root, GEN)), h.read()


def elements(element):
    """Yields the single elements of a pool element, unwrapping list elements."""
    if element.get("element_type") == "minecraft:list_pool_element":
        for e in element.get("elements", []):
            yield from elements(e)
    else:
        yield element


def read(files):
    """(lists the version ships, {(pool, location, variant): processors id})."""
    lists, uses = set(), {}
    for name, data in files:
        if not name.endswith(".json"):
            continue
        if name.startswith(LIST):
            lists.add("procedural_dungeon:" + name[len(LIST):-len(".json")])
        else:
            pool = json.loads(data)
            for entry in pool.get("elements", []):
                for e in elements(entry["element"]):
                    p = e.get("processors")
                    if isinstance(p, str):
                        uses[(name, e.get("location"), e.get("variant"))] = p
    return lists, uses


def main():
    current_root = sys.argv[1]
    out = os.path.join(current_root, "common/src/main/resources/procedural_dungeon/legacy_processor_lists.json")
    current_lists, current_uses = read(files_from_tree(current_root))
    mapping = collections.defaultdict(set)
    unmapped = collections.defaultdict(set)
    for source in sys.argv[2:]:
        name, where = source.split("=", 1)
        files = files_from_git(where[4:]) if where.startswith("git:") else files_from_jar(where)
        lists, uses = read(files)
        named = set(uses.values()) | {l for l in lists if "/profile/" in l}
        for key, old in uses.items():
            if old in current_lists:
                continue
            new = current_uses.get(key)
            if new is None:
                unmapped[old].add(f"{name}: {key}")
            else:
                mapping[old].add(new)
        for old in named - set(uses.values()) - current_lists:
            unmapped[old].add(f"{name}: shipped but no pool element names it")
        print(f"{name}: {len(lists)} lists, {len(set(uses.values()))} named by pools, "
              f"{len({o for o in set(uses.values()) if o not in current_lists})} not generated now")
    hard = {k: v for k, v in unmapped.items() if k not in mapping}
    for k, v in sorted(hard.items()):
        print("UNMAPPED", k, sorted(v)[:3])
    if hard:
        sys.exit(1)
    with open(out) as f:
        legacy = json.load(f)
    strip = lambda id: id.split(":", 1)[1]  # noqa: E731
    for old, new in mapping.items():
        legacy["ids"][strip(old)] = sorted(strip(n) for n in new)
    legacy["ids"] = dict(sorted(legacy["ids"].items()))
    with open(out, "w") as f:
        json.dump(legacy, f, indent=2)
        f.write("\n")
    print(f"mapped {len(mapping)} new ids, {len(legacy['ids'])} in {out}")


if __name__ == "__main__":
    main()
