"""Source checks for GD config consumers, localization and retained TOML contracts.

Run: python -B tools/check_config_contract.py [--baseline <git revision>]
This does not start Minecraft or verify the in-game config screen.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess


ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/main/java"
CONFIG = JAVA / "vibe/liteming/gensokyodanmaku/init/data/YHModConfig.java"
STRING = r'"(?:\\.|[^"\\])*"'
STATEMENT = rf'\b\w+\s*=\s*builder\b(?:{STRING}|[^";])*;'
TOKEN = re.compile(
    rf'\b(Client|Common)\(ModConfigSpec.Builder builder\)'
    rf'|(?P<assign>{STATEMENT})'
    r'|builder\.translation\("[^"]+"\)\.push\("(?P<push>[^"]+)"\)'
    r'|builder\.pop\(\)'
)


def inventory(source):
    entries = {}
    scope = []
    for match in TOKEN.finditer(source):
        if match[1]:
            scope = [match[1].lower()]
        elif match["push"]:
            scope.append(match["push"])
        elif match["assign"]:
            statement = match["assign"]
            field = statement.split("=", 1)[0].strip()
            define = re.search(r'\.(define\w*)\((.*)\)\s*;', statement, re.S)
            assert define, f"Unrecognized config definition: {field}"
            # Keep string contents intact, including whitespace in defaults.
            tokens = re.findall(rf'{STRING}|[^\s]', define[0])
            assert field not in entries, f"Duplicate config field: {field}"
            entries[field] = (".".join(scope), "".join(tokens))
        else:
            scope.pop()
    assert not scope or len(scope) == 1, f"Unbalanced config groups: {scope}"
    return entries


def translation_keys(source):
    return set(re.findall(r'\.translation\("([^"]+)"\)', source))


def validate_builder_context(source):
    # Builder metadata survives statement boundaries and pop(); build() rejects leftovers.
    code = re.sub(rf'{STRING}|/\*[\s\S]*?\*/|//[^\n]*',
                  lambda match: match[0] if match[0].startswith('"') else " ", source)
    for match in re.finditer(rf'\bbuilder\s*\.(?:{STRING}|[^";])*;', code):
        calls = []
        depth = 0
        for token in re.finditer(rf'{STRING}|[()]|\.\s*(\w+)\s*(?=\()', match[0]):
            if token[0] == "(":
                depth += 1
            elif token[0] == ")":
                depth -= 1
            elif token[1] and depth == 0:
                calls.append(token[1])
        assert calls and (calls[-1].startswith("define") or calls[-1] == "push"
                          or calls == ["pop"]), f"Unconsumed builder metadata: {match[0].strip()}"


def load_json(path):
    def unique_pairs(pairs):
        result = {}
        for key, value in pairs:
            if key.startswith("config."):
                assert key not in result, f"Duplicate config language key in {path}: {key}"
            result[key] = value
        return result
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique_pairs)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", help="Check retained paths/defaults/ranges against a git revision")
    args = parser.parse_args()
    source = CONFIG.read_text(encoding="utf-8")
    validate_builder_context(source)
    entries = inventory(source)
    fields = {
        name.strip()
        for declaration in re.findall(
            r'(?m)^\s*public final ModConfigSpec\.\w+(?:<[^;\n]+>)?\s+(\w+(?:,\s*\w+)*)\s*;', source
        )
        for name in declaration.split(",")
    }
    assert fields == set(entries), "Declared and registered config fields differ"
    # Ignore translation literals/comments, and include alias reads such as config.foo.get().
    consumers = []
    for path in JAVA.rglob("*.java"):
        if path == CONFIG:
            continue
        text = path.read_text(encoding="utf-8")
        code = re.sub(rf'{STRING}|/\*[\s\S]*?\*/|//[^\n]*', " ", text)
        if re.search(r'\bYHModConfig\b', code):
            consumers.append(code)
    unused = [field for field in fields if not any(
        re.search(r'\.\s*' + re.escape(field) + r'\b', code) for code in consumers
    )]
    assert not unused, f"Registered config fields with no Java consumers: {sorted(unused)}"

    zh = {}
    for path in (ROOT / "src/test/resources/youkaishomecoming/lang/zh_cn").glob("*.json"):
        zh.update(load_json(path))
    languages = [("Chinese split sources", zh)]
    for namespace in ("youkaishomecoming", "gensokyo_danmaku"):
        base = ROOT / f"src/main/resources/assets/{namespace}/lang"
        languages.extend((str(path.relative_to(ROOT)), load_json(path))
                         for path in (base / "en_us.json", base / "zh_cn.json"))
    labels = translation_keys(source)
    for name, language in languages:
        missing = labels - language.keys()
        assert not missing, f"Missing config labels in {name}: {sorted(missing)}"

    if args.baseline:
        previous = subprocess.check_output(
            ["git", "show", f"{args.baseline}:{CONFIG.relative_to(ROOT).as_posix()}"],
            cwd=ROOT, encoding="utf-8",
        )
        old_entries = inventory(previous)
        changed = [field for field in entries.keys() & old_entries.keys()
                   if entries[field] != old_entries[field]]
        assert not changed, f"Retained config paths/defaults/ranges changed: {sorted(changed)}"
        obsolete = translation_keys(previous) - labels
        obsolete |= {key + ".tooltip" for key in tuple(obsolete)}
        obsolete |= {key.replace("config.youkaishomecoming.", "config.gensokyo_danmaku.")
                     for key in tuple(obsolete)}
        for name, language in languages:
            assert not obsolete.intersection(language), f"Obsolete config labels remain in {name}"
        print(f"Retained TOML contracts unchanged; removed {len(old_entries.keys() - entries.keys())} settings.")
    print(f"Config contract OK: {len(entries)} settings have code readers and complete bilingual labels.")


if __name__ == "__main__":
    main()
