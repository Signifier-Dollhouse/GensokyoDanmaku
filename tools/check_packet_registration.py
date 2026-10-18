"""Check every GD SerialPacketBase implementation has exactly one registration.

Source contract check only; does not start Minecraft or exercise packet codecs.
Run: python tools/check_packet_registration.py
"""
from collections import Counter
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/main/java/vibe/liteming/gensokyodanmaku"


def check(registrations=None):
    definitions = {}
    for path in SOURCE.rglob("*.java"):
        source = path.read_text(encoding="utf-8")
        for name in re.findall(r"implements\s+SerialPacketBase<(\w+)>", source):
            assert name not in definitions, f"Ambiguous packet name: {name}"
            definitions[name] = path
    source = registrations if registrations is not None else (SOURCE / "init/GDMPackets.java").read_text(encoding="utf-8")
    entries = re.findall(r"to(Client|Server)\(([\w.]+)\.class\);", source)
    counts = Counter(name.rsplit(".", 1)[-1] for _, name in entries)
    missing = definitions.keys() - counts.keys()
    unknown = counts.keys() - definitions.keys()
    duplicates = {name for name, count in counts.items() if count != 1}
    assert not missing, f"Unregistered payloads: {sorted(missing)}"
    assert not unknown, f"Unknown payloads: {sorted(unknown)}"
    assert not duplicates, f"Duplicate payloads: {sorted(duplicates)}"
    for direction, reference in entries:
        name = reference.rsplit(".", 1)[-1]
        if name.endswith("ToClient"):
            assert direction == "Client", f"Wrong direction: {name}"
        if name.endswith("ToServer"):
            assert direction == "Server", f"Wrong direction: {name}"
    return len(definitions)


if __name__ == "__main__":
    count = check()
    source = (SOURCE / "init/GDMPackets.java").read_text(encoding="utf-8")
    removed = re.sub(r"\s*toClient\([^;]*SpellCardPresentationToClient\.class\);", "", source)
    try:
        check(removed)
    except AssertionError as error:
        assert "SpellCardPresentationToClient" in str(error), error
    else:
        raise AssertionError("Missing-presentation regression was not detected")
    print(f"PASS: {count} GD payloads registered exactly once; missing-presentation regression detected")
