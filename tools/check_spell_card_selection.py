"""Run production card selection/dispatch with inventory and payment adapters.

No NeoForge startup, actual payment providers, Curios reflection or network delivery.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/vibe/liteming/gensokyodanmaku"


def main():
    source = (ROOT / "content/capability/GrazeHelper.java").read_text(encoding="utf-8")
    methods = "\n".join(method(source, signature) for signature in (
        "public static boolean isSpellStack(", "public static boolean hasSpellCard(",
        "private static ItemStack findSpellItem(", "public static ItemStack findSpellCard(",
        "private static boolean isAvailableSpellStack(", "public static ItemStack findNonSpell(",
        "private static boolean isAvailableNonSpell(", "public static ItemStack findSpellCardForAutoBomb(",
        "private static ItemStack findBombCard(", "public static boolean castSpell(ServerPlayer player)",
        "public static boolean castSpell(ServerPlayer player, ItemStack stack)"))
    assert "content.client." not in methods and "Minecraft" not in methods
    methods = methods.replace("dev.xkmc.danmakuapi.content.item.SpellItem", "ApiSpellItem")
    for prefix in ("vibe.liteming.gensokyodanmaku.content.item.danmaku.",
                   "vibe.liteming.gensokyodanmaku.content.spell.definition.",
                   "vibe.liteming.gensokyodanmaku.content.spell.client."):
        methods = methods.replace(prefix, "")
    java = r"""
import java.util.*;import java.util.function.Predicate;
class Player {
 ItemStack main=ItemStack.EMPTY,off=ItemStack.EMPTY;final Inventory inventory=new Inventory();final List<ItemStack> curios=new ArrayList<>();
 final GrazeCapability cap=new GrazeCapability();boolean forbidden,creative,operator;final Set<Object> cooldowns=new HashSet<>();
 ItemStack getMainHandItem(){return main;}ItemStack getOffhandItem(){return off;}Inventory getInventory(){return inventory;}
 Abilities getAbilities(){return new Abilities(creative);}static class Abilities {boolean instabuild;Abilities(boolean value){instabuild=value;}} }
class Inventory {final List<ItemStack> items=new ArrayList<>();}
class ServerPlayer extends Player {Cooldowns getCooldowns(){return new Cooldowns(cooldowns);}record Cooldowns(Set<Object> items){boolean isOnCooldown(Object item){return items.contains(item);}}}
class ItemStack {static final ItemStack EMPTY=new ItemStack("empty",new Object());final String id;final Object item;
 int count=1;boolean ready=true,afford=true,entry=true,single;SpellCardType type=SpellCardType.NORMAL;
 ItemStack(String id,Object item){this.id=id;this.item=item;}Object getItem(){return item;}boolean isEmpty(){return this==EMPTY||count==0;}
 ItemStack copyWithCount(int n){var copy=new ItemStack(id,item);copy.count=n;return copy;}}
enum SpellCardType {NORMAL,NON_SPELL,LAST_SPELL}
interface ISpellItem {boolean isCastReady(ItemStack stack);boolean castSpell(ItemStack stack,Player player,boolean consume,boolean cooldown);}
class Card implements ISpellItem {int casts;boolean success=true;
 public boolean isCastReady(ItemStack s){return s.ready;}public boolean castSpell(ItemStack s,Player p,boolean consume,boolean cooldown){casts++;if(success&&s.single&&consume)s.count--;return success;}}
class ApiSpellItem {}class DynamicSpellItem extends Card {static boolean isNonSpell(ItemStack s){return s.type==SpellCardType.NON_SPELL;}static SpellCardType getCardType(ItemStack s){return s.type;}}
class GrazeCapability {static final GrazeCapability HOLDER=new GrazeCapability();int bomb=1;final Set<String> unavailable=new HashSet<>();
 GrazeCapability get(Player p){return p.cap;}boolean isSpellCardUnavailable(String key){return unavailable.contains(key);}int getBomb(){return bomb;}}
class SpellItemCost {static boolean canAfford(ServerPlayer p,ItemStack s){return s.afford;}static boolean canAffordCombatEntry(ServerPlayer p,ItemStack s){return s.entry;}}
class CuriosSpellCards {static ItemStack findFirstSpellItem(Player p,Predicate<ItemStack> predicate){return p.curios.stream().filter(s->s.getItem() instanceof ISpellItem item&&item.isCastReady(s)&&predicate.test(s)).findFirst().orElse(ItemStack.EMPTY);}}
record SpellCardActivationToClient(ItemStack stack){}
class GensokyoDanmaku {static final GensokyoDanmaku HANDLER=new GensokyoDanmaku();int sent;ItemStack last;
 void toClientPlayer(SpellCardActivationToClient packet,ServerPlayer p){sent++;last=packet.stack();}}
class GrazeHelper {static String spellCardKey(ItemStack s){return s.id;}static boolean forbidSpellCardWithMessage(Player p){return p.forbidden;}
 METHODS
}
public class CheckSpellCardSelection {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static ItemStack card(String name){return new ItemStack(name,new Card());}
 static ItemStack dynamic(String name,SpellCardType type){var s=new ItemStack(name,new DynamicSpellItem());s.type=type;return s;}
 public static void main(String[] args){
  var p=new ServerPlayer();p.operator=true;check(!GrazeHelper.hasSpellCard(p),"OP without card qualified for combat");
  p.main=dynamic("nonspell",SpellCardType.NON_SPELL);check(!GrazeHelper.hasSpellCard(p),"nonspell qualified as a real card");
  check(GrazeHelper.findNonSpell(p)==p.main,"nonspell lookup lost");
  p.main=card("main");p.off=card("off");var inventory=card("inventory");p.inventory.items.add(inventory);var accessory=card("curio");p.curios.add(accessory);
  check(GrazeHelper.findSpellCard(p)==p.main,"main hand lost priority");p.main.ready=false;
  check(GrazeHelper.findSpellCard(p)==p.off,"offhand did not replace incomplete main");p.cap.unavailable.add("off");
  check(GrazeHelper.findSpellCard(p)==inventory,"broken offhand blocked inventory");inventory.afford=false;
  check(GrazeHelper.findSpellCard(p)==accessory,"unaffordable inventory blocked accessory");
  check(GrazeHelper.hasSpellCard(p),"entry incorrectly required noncombat cast price");inventory.entry=false;accessory.entry=false;
  check(!GrazeHelper.hasSpellCard(p),"entry ignored entry preflight");
  p.main=ItemStack.EMPTY;p.off=ItemStack.EMPTY;p.inventory.items.clear();p.curios.clear();
  p.main=new ItemStack("unsupported-api",new ApiSpellItem());check(!GrazeHelper.hasSpellCard(p),"uncastable API item qualified for GD dispatch");
  p.main=dynamic("last",SpellCardType.LAST_SPELL);var ordinary=card("ordinary");p.off=ordinary;
  check(GrazeHelper.findSpellCardForAutoBomb(p)==ordinary,"last spell preempted ordinary bomb");ordinary.afford=false;
  check(GrazeHelper.findSpellCardForAutoBomb(p).isEmpty(),"last spell chosen while bomb remains");p.cap.bomb=0;
  check(GrazeHelper.findSpellCardForAutoBomb(p)==p.main,"last fallback unavailable at zero bomb");
  p.off=card("off2");p.cooldowns.add(p.off.item);p.curios.add(accessory);accessory.afford=true;
  check(GrazeHelper.findSpellCardForAutoBomb(p)==accessory,"cooldown blocked usable accessory bomb");
  p.main=card("cast");p.main.single=true;int sent=GensokyoDanmaku.HANDLER.sent;
  check(GrazeHelper.castSpell(p)&&p.main.count==0,"server selection/dispatch did not consume card");
  check(GensokyoDanmaku.HANDLER.sent==sent+1&&GensokyoDanmaku.HANDLER.last.count==1,"activation packet lost consumed card snapshot");
  p.main=card("cooldown");p.cooldowns.add(p.main.item);sent=GensokyoDanmaku.HANDLER.sent;
  check(!GrazeHelper.castSpell(p,p.main)&&((Card)p.main.item).casts==0,"script cast bypassed cooldown");
  check(GensokyoDanmaku.HANDLER.sent==sent,"rejected cast announced activation");
  p.main=card("forbidden");p.forbidden=true;check(!GrazeHelper.castSpell(p,p.main),"normal card ignored spell gate");
  var toggle=dynamic("toggle",SpellCardType.NON_SPELL);check(GrazeHelper.castSpell(p,toggle),"nonspell off bypass removed");
  p.forbidden=false;p.main=card("failed");((Card)p.main.item).success=false;sent=GensokyoDanmaku.HANDLER.sent;
  check(!GrazeHelper.castSpell(p,p.main)&&GensokyoDanmaku.HANDLER.sent==sent,"failed cast announced activation");
  check(GrazeHelper.findSpellCard(null).isEmpty()&&!GrazeHelper.hasSpellCard(null),"null player lookup failed");
  System.out.println("PASS: server-only selection, hands/inventory/Curios order, entry/cast preflight, unavailable/nonspell/API guards, bomb/last priority, cooldown/gate and activation snapshot");
 }
}
""".replace("METHODS", methods)
    with tempfile.TemporaryDirectory(prefix="gd-card-selection-") as folder:
        source = Path(folder) / "CheckSpellCardSelection.java"
        source.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(source)], check=True)
        subprocess.run(["java", "-cp", folder, "CheckSpellCardSelection"], check=True)


if __name__ == "__main__":
    main()

