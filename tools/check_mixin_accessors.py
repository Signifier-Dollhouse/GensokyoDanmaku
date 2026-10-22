"""Check built Mixin accessors/invokers against real target class descriptors.

Run after jar. An optional argument selects a deployed Minecraft jar instead of
the development merged jar. This does not run the Mixin transformer or the game.
"""
from functools import lru_cache
from pathlib import Path
import os
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]


def main():
    artifacts = ROOT / "build/moddev/artifacts"
    minecraft = Path(sys.argv[1]) if len(sys.argv) > 1 else next(artifacts.glob("*-merged.jar"))
    mod = next(p for p in (ROOT / "build/libs").glob("*.jar") if not p.name.endswith("-sources.jar"))
    libraries = [p for p in (ROOT / "libs").glob("*.jar") if not p.name.endswith("-sources.jar")]
    classpath = os.pathsep.join(str(p) for p in [mod, minecraft, *libraries])

    @lru_cache(None)
    def members(class_name):
        result = subprocess.run(["javap", "-p", "-s", "-classpath", classpath, class_name],
                                check=True, capture_output=True, text=True, encoding="utf-8")
        methods, fields = {}, {}
        for declaration, descriptor in re.findall(r"(?m)^  (.+);\n    descriptor: (\S+)", result.stdout):
            if "(" in declaration:
                name = re.search(r"([\w$<>]+)\(", declaration).group(1)
                methods.setdefault(name, set()).add(descriptor)
            else:
                fields[declaration.rsplit(" ", 1)[-1]] = descriptor
        return methods, fields

    count = 0
    config = (ROOT / "src/main/java/vibe/liteming/gensokyodanmaku/mixin")
    for source in sorted(config.rglob("*.java")):
        code = source.read_text("utf-8")
        accessors = re.findall(r'@(Invoker|Accessor)\("([^"]+)"\)\s+[^;{]+?\b([\w$]+)\s*\(', code)
        if not accessors:
            continue
        target = re.search(r"@Mixin\(\s*(?:value\s*=\s*)?(\w+)\.class", code).group(1)
        imports = dict((name.rsplit(".", 1)[-1], name)
                       for name in re.findall(r"(?m)^import ([\w.]+);", code))
        package = re.search(r"package ([\w.]+);", code).group(1)
        built_methods, _ = members(package + "." + source.stem)
        target_methods, target_fields = members(imports[target])
        for kind, target_name, proxy_name in accessors:
            descriptors = built_methods[proxy_name]
            assert len(descriptors) == 1, (source.name, proxy_name, descriptors)
            descriptor = next(iter(descriptors))
            if kind == "Invoker":
                actual = target_methods.get(target_name, set())
                assert descriptor in actual, (source.name, target_name, descriptor, actual)
            else:
                assert descriptor.startswith("()"), "Add setter accessor handling if one is introduced"
                assert target_fields.get(target_name) == descriptor[2:], (source.name, target_name, descriptor)
            count += 1
    assert count >= 5, "Expected loot, item spell cache/tickers/target and renderer accessors"
    print(f"PASS: {count} built Mixin accessor/invoker descriptors match real target classes ({minecraft.name})")


if __name__ == "__main__":
    main()
