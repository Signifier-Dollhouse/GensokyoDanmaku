"""Check spell data-pack paths/references and rank predicates, without game Codec startup."""
import argparse
import json
from pathlib import Path
import re
import zipfile


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", type=Path)
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    resources = root / "src/main/resources"
    base = resources / "data"
    java = root / "src/main/java/vibe/liteming/gensokyodanmaku"
    item_source = (java / "init/registrate/GDMItems.java").read_text("utf-8")
    registered = set(re.findall(r'(?:\.item|preset)\("([a-z_]+)"', item_source))
    checked = []

    def load(path):
        checked.append(path)
        return json.loads(path.read_text("utf-8"))

    def reference(kind, value):
        namespace, path = value.split(":", 1)
        return base / namespace / kind / (path + ".json")

    advancements = list((base / "youkaishomecoming/advancement").rglob("*.json"))
    assert len(advancements) == 6
    for path in advancements:
        obj = load(path)
        if "parent" in obj and not obj["parent"].startswith("minecraft:"):
            assert reference("advancement", obj["parent"]).exists(), path
        if "display" in obj:
            icon = obj["display"]["icon"]
            assert "item" not in icon and icon["id"].split(":")[1] in registered, path
        for kind, key in [("loot_table", "loot"), ("recipe", "recipes")]:
            for value in obj.get("rewards", {}).get(key, []):
                assert reference(kind, value).exists(), (path, value)
        names = set(obj["criteria"])
        assert all(set(group) <= names for group in obj["requirements"]), path
        for criterion in obj["criteria"].values():
            for item in criterion.get("conditions", {}).get("items", []):
                assert "nbt" not in item and "tag" not in item, path
    ranks = dict((name, int(tier)) for name, tier in re.findall(
        r'\w+\("([a-z_]+)", "[^"]+", "[^"]+", (\d+),',
        (java / "content/spell/analysis/SpellCardRank.java").read_text("utf-8")))
    for name, threshold in [("spellcard_tier6", 6), ("spellcard_tier12", 12)]:
        obj = load(base / "youkaishomecoming/advancement/main" / (name + ".json"))
        selected = set()
        for criterion in obj["criteria"].values():
            predicate = criterion["conditions"]["items"][0]
            assert predicate["items"] == ["gensokyo_danmaku:dynamic_spell"]
            selected.add(predicate["predicates"]["minecraft:custom_data"]["yh_spell_rank"])
        assert selected == {rank for rank, tier in ranks.items() if tier >= threshold}, name
    presets = dict(re.findall(r'preset\("(spell_[a-z_]+)", (\w+)::new', item_source))
    collection = load(base / "youkaishomecoming/advancement/main/spellcard_collection.json")
    expected = {'reimu', 'marisa', 'sanae', 'koishi', 'mystia', 'remilia',
                'yukari_laser', 'yukari_butterfly', 'clownpiece'}
    assert set(collection['criteria']) == expected
    assert set(presets) == {'spell_' + name for name in expected}
    tags = load(base / 'gensokyo_danmaku/tags/item/preset_spell.json')['values']
    en = load(resources / 'assets/gensokyo_danmaku/lang/en_us.json')
    zh = load(resources / 'assets/gensokyo_danmaku/lang/zh_cn.json')
    for item in registered:
        key = 'item.gensokyo_danmaku.' + item
        assert en.get(key) and zh.get(key), ('missing registered GD item translation', key)
    for name in expected:
        card = 'spell_' + name
        predicate = collection['criteria'][name]['conditions']['items'][0]
        assert predicate == {'items': ['gensokyo_danmaku:' + card]}, name
        assert 'gensokyo_danmaku:' + card in tags
        model = load(resources / 'assets/gensokyo_danmaku/models/item' / (card + '.json'))
        namespace, texture = model['textures']['layer0'].split(':')
        assert (resources / 'assets' / namespace / 'textures' / (texture + '.png')).exists()
        assert en['item.gensokyo_danmaku.' + card] and zh['item.gensokyo_danmaku.' + card]
        source = (java / 'content/spell/player' / (presets[card] + '.java')).read_text('utf-8')
        assert 'extends PlayerItemSpell' in source, card
    recipes = list(base.glob("*/recipe/*.json"))
    assert len(recipes) == 12
    for path in recipes:
        obj = load(path)
        assert obj["result"]["id"].split(":")[1] in registered, path
    loot = list((base / "gensokyo_danmaku/loot_table").glob("*.json"))
    assert len(loot) == 4
    for path in loot:
        obj = load(path)
        for pool in obj["pools"]:
            for entry in pool["entries"]:
                assert entry["name"].split(":")[1] in registered, path
    if args.jar:
        with zipfile.ZipFile(args.jar) as jar:
            for path in checked:
                assert jar.read(path.relative_to(resources).as_posix()) == path.read_bytes(), path
    print("PASS: spell progression/collection paths, nine native card registrations/models/languages, exact tier predicates, rewards and 12 recipes" +
          ("; built jar matches sources" if args.jar else ""))


if __name__ == "__main__":
    main()
