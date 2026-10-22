"""Check actual GD keys and execute saved-card name resolution with adapters.

Run after organizeLang. Optional --jar verifies packaged language bytes. Does
not start Minecraft or prove real Component/Codec transport or GUI rendering.
"""
from pathlib import Path
import argparse
import json
import re
import subprocess
import sys
import tempfile
import zipfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path)
    args = parser.parse_args()
    paths = [ROOT / f'src/main/resources/assets/gensokyo_danmaku/lang/{lang}.json'
             for lang in ('en_us', 'zh_cn')]
    languages = [json.loads(p.read_text('utf-8')) for p in paths]
    definitions = (JAVA / 'content/spell/game/MigratedSpellCards.java').read_text('utf-8')
    characters = re.findall(r'var id = rl\("([a-z_]+)"', definitions)
    assert len(characters) == 17
    name_keys = ['spell.touhou_little_maid.' + name + '.name' for name in characters]
    name_keys += ['spell.fairy.' + str(i) + '.name' for i in range(18)]
    name_keys += ['spell.fairy.generic.name', 'entity.youkaishomecoming.rumia',
                  'entity.youkaishomecoming.ex_rumia']
    registry = JAVA / 'init/registrate'
    groups = [
        ('item', 'GDMItems.java', r'(?:item|preset)\("([a-z_]+)"'),
        ('entity', 'GDMEntities.java', r'entity\("([a-z_]+)"'),
        ('effect', 'YHEffects.java', r'genEffect\("([a-z_]+)"'),
        ('attribute', 'YHAttributes.java', r'reg\(reg, "([a-z_]+)"'),
    ]
    registry_keys = [kind + '.gensokyo_danmaku.' + name for kind, file, pattern in groups
                     for name in re.findall(pattern, (registry / file).read_text('utf-8'))]
    required = registry_keys + name_keys + ['gensokyo_danmaku.spell_circle.saved',
        'gensokyo_danmaku.spell_circle.deleted', 'gensokyo_danmaku.spell.snapshot_confirm.saved',
        'gensokyo_danmaku.spell.unknown']
    for lang, data in zip(('en_us', 'zh_cn'), languages):
        for key in required:
            assert data.get(key) and data[key] != key, (lang, key)
        for key in name_keys:
            if key.startswith('spell.'):
                assert key[:-4] + 'desc' in data, (lang, key, 'description falls back to raw key')
    # Execute the real item bind/create/getName methods, not a copied naming rule.
    item = (JAVA / 'content/item/danmaku/DynamicSpellItem.java').read_text('utf-8')
    methods = '\n'.join(method(item, signature) for signature in (
        'public static SpellDefinition getSpellDefinition(ItemStack stack)',
        'public static ResourceLocation getSpellId(ItemStack stack)',
        'public static void bindSpellId(ItemStack stack, ResourceLocation spellId)',
        'private static void setSpellId(ItemStack stack, ResourceLocation spellId)',
        'public static ItemStack createStack(Item item, ResourceLocation spellId, boolean singleUse)',
        'public Component getName(ItemStack stack)',
    ))
    display = (JAVA / 'content/spell/definition/SpellDisplay.java').read_text('utf-8')
    display_methods = method(display, 'public Component displayName()') + '\n' + method(display, 'public static Component displayText(')
    samples = ','.join(json.dumps(k) for k in name_keys)
    maps = []
    for data in languages:
        maps.append('Map.ofEntries(' + ','.join('Map.entry(' + json.dumps(k) + ',' +
                    json.dumps(data[k], ensure_ascii=True) + ')' for k in name_keys) + ')')
    java = r'''
import java.util.*;
class Component {
 final String key,fallback;Component(String key,String fallback){this.key=key;this.fallback=fallback;}
 static Component literal(String text){return new Component(null,text);}
 static Component translatableWithFallback(String key,String fallback,Component literal){return new Component(key,literal.fallback);}
 String resolve(Map<String,String> language){return language.getOrDefault(key,fallback);}
}
record ResourceLocation(String id){static ResourceLocation tryParse(String text){return new ResourceLocation(text);}public String toString(){return id;}}
class CompoundTag {final Map<String,Object> values=new HashMap<>();
 String getString(String key){return (String)values.getOrDefault(key,"");}
 void putString(String key,String value){values.put(key,value);}void putBoolean(String key,boolean value){values.put(key,value);}}
class DataComponents {static final Object CUSTOM_DATA=new Object();}
class ItemStack {final Item item;final CompoundTag tag=new CompoundTag();ItemStack(Item item){this.item=item;}
 boolean has(Object type){return !tag.values.isEmpty();}}
class Item {public Component getName(ItemStack stack){return new Component("item.gensokyo_danmaku.dynamic_spell","");}}
class SpellDisplay {final String name;SpellDisplay(String name){this.name=name;}DISPLAY}
record SpellDefinition(SpellDisplay display) {}
class SpellRegistry {static final Map<ResourceLocation,SpellDefinition> values=new HashMap<>();static SpellDefinition get(ResourceLocation id){return values.get(id);}}
class DynamicSpellItem extends Item {
 static final String TAG_SPELL_ID="spell_id",TAG_SINGLE_USE="single_use";
 static CompoundTag getTag(ItemStack stack){return stack.tag;}
 static void updateTag(ItemStack stack,java.util.function.Consumer<CompoundTag> action){action.accept(stack.tag);}
 METHODS
}
public class CheckSavedCardNames {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 public static void main(String[] args){
  var item=new DynamicSpellItem();var blank=new ItemStack(item);
  check(item.getName(blank).key.equals("item.gensokyo_danmaku.dynamic_spell"),"blank card base key changed");
  var en=EN;var zh=ZH;int index=0;
  for(String key:List.of(SAMPLES)){
   var id=new ResourceLocation("example:spell_"+index++);var definition=new SpellDefinition(new SpellDisplay(key));
   SpellRegistry.values.put(id,definition);
   var saved=new ItemStack(item);DynamicSpellItem.bindSpellId(saved,id);
   var name=item.getName(saved);check(key.equals(name.key),"saved blank card lost definition name");
   check(name.resolve(en).equals(en.get(key))&&name.resolve(zh).equals(zh.get(key)),"saved title was frozen to one language");
   var given=DynamicSpellItem.createStack(item,id,false);check(item.getName(given).key.equals(key),"given card differs from saved blank card");
   DynamicSpellItem.bindSpellId(saved,new ResourceLocation("example:other"));check(DynamicSpellItem.getSpellId(saved).equals(id),"naming changed existing binding");
  }
  var raw=new SpellDisplay("My {card} %s").displayName();check(raw.resolve(en).equals("My {card} %s"),"custom text was formatted or lost");
  System.out.println("PASS: real saved/given card naming, built-in title keys, deferred language selection, custom literal fallback and binding stability");
 }
}
'''.replace('DISPLAY', display_methods).replace('METHODS', methods)
    # The production definition exposes display as a field, not a record accessor.
    java = java.replace('record SpellDefinition(SpellDisplay display) {}',
                        'class SpellDefinition {final SpellDisplay display;SpellDefinition(SpellDisplay display){this.display=display;}}')
    java = java.replace('SAMPLES', samples).replace('EN;', maps[0] + ';').replace('ZH;', maps[1] + ';')
    with tempfile.TemporaryDirectory(prefix='gd-card-names-') as directory:
        path = Path(directory) / 'CheckSavedCardNames.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'CheckSavedCardNames'], check=True)
    if args.jar:
        with zipfile.ZipFile(args.jar) as jar:
            for path in paths:
                assert jar.read(path.relative_to(ROOT / 'src/main/resources').as_posix()) == path.read_bytes(), path
    print(f'PASS: {len(registry_keys)} registered GD labels and {len(name_keys)} built-in name keys in both languages' +
          ('; packaged language bytes match sources' if args.jar else ''))


if __name__ == '__main__':
    main()
