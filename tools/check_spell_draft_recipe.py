"""Exercise production draft assembly/matching with inventory adapters, without game/Codec startup."""
from pathlib import Path
import subprocess, tempfile, sys
sys.dont_write_bytecode=True
from check_player_clone_lifecycle import method
from check_certification_migration import simple
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/vibe/liteming/gensokyodanmaku/content/spell/item/SpellDraftRecipe.java').read_text(encoding='utf-8')
methods='\n'.join(method(s,v) for v in ['private static boolean isPreset(', 'public ItemStack assemble(', 'public boolean matches(', 'public ItemStack getResultItem('])
methods=simple(methods).replace('SpellDraftRecipe::','Recipe::').replace('net.minecraft.core.component.DataComponents.', 'DataComponents.').replace('net.minecraft.world.item.component.CustomData.', 'CustomData.').replace('net.minecraft.world.level.Level','Level')
java=r"""
import java.util.*;
class ResourceLocation {String id;ResourceLocation(String s){id=s;}}
class HolderLookup {interface Provider {}}
class Level {}
class Tag extends HashMap<String,Object> {Tag copy(){var t=new Tag();t.putAll(this);return t;}}
class DataComponents {static final String CUSTOM_DATA="data";}
class CustomData {static Tag of(Tag t){return t.copy();}}
class Items {static final Object WATER_BUCKET=new Object(), PAPER=new Object();}
class ItemStack {
 static final ItemStack EMPTY=new ItemStack(null);Object item;Tag data=new Tag();
 ItemStack(Object i){item=i;}Object getItem(){return item;}boolean isEmpty(){return item==null;}
 boolean is(Object i){return i==item;}boolean has(String key){return !data.isEmpty();}
 void set(String key,Tag t){data=t.copy();}ItemStack copy(){var r=new ItemStack(item);r.data=data.copy();return r;}
}
enum SpellCardType {NORMAL,NON_SPELL,TIMEOUT_SPELL}
class SpellAuraItem {SpellCardType type;boolean ex;SpellAuraItem(SpellCardType t,boolean e){type=t;ex=e;}boolean isEx(){return ex;}SpellCardType type(){return type;}}
record SpellCardRank(int tierNumber) {static SpellCardRank fromTier(int n){return new SpellCardRank(n);}String createBudget(){return "budget"+tierNumber;}}
class DynamicSpellItem {
 static ResourceLocation getSpellId(ItemStack s){return (ResourceLocation)s.data.get("id");}
 static boolean isComplete(ItemStack s){return Boolean.TRUE.equals(s.data.get("complete"));}
 static void setComplete(ItemStack s,boolean v){s.data.put("complete",v);}
 static SpellCardRank getRank(ItemStack s){return (SpellCardRank)s.data.getOrDefault("rank",new SpellCardRank(1));}
 static void setRank(ItemStack s,SpellCardRank r){s.data.put("rank",r);}
 static void setDraftBudget(ItemStack s,String b){s.data.put("budget",b);}
 static Tag getTag(ItemStack s){return s.data.copy();}
 static void updateTag(ItemStack s,java.util.function.Consumer<Tag> c){c.accept(s.data);}
 static void clearMissingDraftBinding(ItemStack s){s.data.remove("missing");}
 static void setCardFaceRefreshRequired(ItemStack s,boolean b){s.data.put("refresh",b);}
 static SpellCardType getCardType(ItemStack s){return (SpellCardType)s.data.getOrDefault("type",SpellCardType.NORMAL);}
 static void setCardType(ItemStack s,SpellCardType t){s.data.put("type",t);}
 static boolean isExSpell(ItemStack s){return Boolean.TRUE.equals(s.data.get("ex"));}
 static void setExSpell(ItemStack s,boolean v){s.data.put("ex",v);}
}
class CertifiedSpellValidator {
 static final String TAG_CERTIFIED_HASH="hash",TAG_CERTIFICATE_ID="certificate",TAG_CERTIFIED_DURATION="duration",TAG_CERTIFIED_COST="cost";
 static boolean isCertified(ItemStack s){return s.data.containsKey(TAG_CERTIFIED_HASH);}
}
class SpellRegistry {static boolean hasDefault(ResourceLocation id){return id.id.equals("builtin");}}
record CraftingInput(List<ItemStack> items) {int size(){return items.size();}ItemStack getItem(int i){return items.get(i);}int ingredientCount(){return (int)items.stream().filter(s->!s.isEmpty()).count();}}
class ShapelessRecipe {
 static final Object CARD=new DynamicSpellItem();
 ItemStack assemble(CraftingInput input,HolderLookup.Provider access){return new ItemStack(CARD);}
 boolean matches(CraftingInput input,Level level){return true;}
 ItemStack getResultItem(HolderLookup.Provider access){return new ItemStack(CARD);}
}
class Recipe extends ShapelessRecipe {
 ResourceLocation bossSpell;
 METHODS
}
public class CheckRecipe {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static ItemStack card(int tier){var c=new ItemStack(ShapelessRecipe.CARD);DynamicSpellItem.setRank(c,new SpellCardRank(tier));c.data.put("budget","custom");c.data.put("owner","Alice");return c;}
 static ItemStack aura(SpellCardType type,boolean ex){return new ItemStack(new SpellAuraItem(type,ex));}
 static CraftingInput input(ItemStack...a){return new CraftingInput(List.of(a));}
 public static void main(String[]args){
  var r=new Recipe();var card=card(4);card.data.put("id",new ResourceLocation("custom"));card.data.put("hash","old");card.data.put("certificate","old");DynamicSpellItem.setComplete(card,true);
  var washed=r.assemble(input(card,new ItemStack(Items.WATER_BUCKET)),null);
  check(washed.data.get("owner").equals("Alice") && DynamicSpellItem.getRank(washed).tierNumber()==4,"wash lost bound card");
  check(!CertifiedSpellValidator.isCertified(washed)&&!DynamicSpellItem.isComplete(washed)&&Boolean.TRUE.equals(washed.data.get("refresh")),"wash retained certificate or stale photo");
  check(CertifiedSpellValidator.isCertified(card)&&DynamicSpellItem.isComplete(card),"assembly mutated input");
  check(!r.matches(input(card,aura(SpellCardType.TIMEOUT_SPELL,false)),null),"converted completed card");
  var draft=card(5);var timeout=aura(SpellCardType.TIMEOUT_SPELL,false);
  check(r.matches(input(draft,timeout),null),"valid aura rejected");
  var converted=r.assemble(input(draft,timeout),null);
  check(DynamicSpellItem.getCardType(converted)==SpellCardType.TIMEOUT_SPELL&&converted.data.get("budget").equals("custom"),"aura lost draft budget/type");
  DynamicSpellItem.setCardType(draft,SpellCardType.NON_SPELL);
  check(!r.matches(input(draft,aura(SpellCardType.NORMAL,true)),null),"nonspell EX allowed");
  check(!r.matches(input(card(1),card(2)),null),"arbitrary drafts upgrade");
  var preset=card(1);preset.data.put("id",new ResourceLocation("builtin"));DynamicSpellItem.setComplete(preset,true);
  check(r.matches(input(card(5),preset),null),"builtin upgrade rejected");
  for(var i:List.of(input(card(5),preset),input(preset,card(5)))){
   var out=r.assemble(i,null);check(DynamicSpellItem.getRank(out).tierNumber()==6&&out.data.get("owner").equals("Alice"),"upgrade order/data");
  }
  check(!r.matches(input(preset,preset),null),"two presets treated as draft");
  System.out.println("PASS: draft wash/upgrade, input immutability, ownership/budget preservation, certificate stripping, aura/EX restrictions");
 }
}
""".replace('METHODS',methods)
with tempfile.TemporaryDirectory(prefix='gd-draft-recipe-') as folder:
 p=Path(folder)/'CheckRecipe.java';p.write_text(java,encoding='utf-8')
 subprocess.run(['javac','-encoding','UTF-8','-d',folder,str(p)],check=True)
 subprocess.run(['java','-cp',folder,'CheckRecipe'],check=True)
