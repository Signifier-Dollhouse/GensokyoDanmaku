"""Run production native card cast and player-spell clock methods with narrow adapters.

Does not validate live Mixin transformation, rendering or network delivery.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method


def main():
    base = Path(__file__).resolve().parents[1] / 'src/main/java/vibe/liteming/gensokyodanmaku'
    item = (base / 'content/item/danmaku/SpellItem.java').read_text('utf-8')
    clock = (base / 'content/spell/item/PlayerItemSpell.java').read_text('utf-8')
    helper = (base / 'content/capability/GrazeHelper.java').read_text('utf-8')
    cast = method(item, 'public boolean castSpell(').replace('@Nullable ', '')
    clock_methods = '\n'.join(method(clock, s) for s in (
        'public void start(', 'public boolean tick(', 'private void updateTargetPosition('
    )).replace('@Nullable ', '')
    dispatcher = method(helper, 'public static boolean castSpell(ServerPlayer player, ItemStack stack)').replace(
        'vibe.liteming.gensokyodanmaku.content.spell.client.', '')
    java = r'''
import java.util.*;
import java.util.function.*;
record Vec3(double x,double y,double z) {
 Vec3 add(double x,double y,double z){return new Vec3(this.x+x,this.y+y,this.z+z);}
 Vec3 add(Vec3 v){return add(v.x,v.y,v.z);}Vec3 scale(double f){return new Vec3(x*f,y*f,z*f);}}
class LivingEntity {Vec3 pos=new Vec3(0,0,0);boolean alive=true;
 Vec3 position(){return pos;}float getBbHeight(){return 2;}}
class Player extends LivingEntity {boolean permission=true,forbidden,fireLocked,creative;
 final Abilities abilities=new Abilities();Abilities getAbilities(){abilities.instabuild=creative;return abilities;}
 static class Abilities {boolean instabuild;}}
class ServerLevel {}
class ServerPlayer extends Player {int cooldowns;final ServerLevel level=new ServerLevel();
 ServerLevel serverLevel(){return level;}ServerPlayer getCooldowns(){return this;}boolean isOnCooldown(Object item){return false;}
 void addCooldown(Object item,int ticks){if(ticks!=60)throw new AssertionError();cooldowns++;}}
class ItemStack {final Object item;int count=1;boolean singleUse;
 ItemStack(Object i){item=i;}ItemStack copyWithCount(int n){var s=new ItemStack(item);s.count=n;return s;}Object getItem(){return item;}void shrink(int n){count-=n;}}
interface ISpellItem {boolean castSpell(ItemStack s,Player p,boolean consume,boolean cooldown);}
class SpellPermissionService {static boolean canCastWithMessage(Player p){return p.permission;}}
class SpellItemCost {static int attempts;static boolean affordable=true;
 static boolean tryPay(ServerPlayer p,int duration){attempts++;return affordable;}}
class DynamicSpellItem {static boolean isNonSpell(ItemStack s){return false;}static ItemStack getTag(ItemStack s){return s;}}
record SpellCardActivationToClient(ItemStack stack) {}
class GensokyoDanmaku {static final GensokyoDanmaku HANDLER=new GensokyoDanmaku();void toClientPlayer(Object message,ServerPlayer player){}}
class YHModConfig {static final YHModConfig COMMON=new YHModConfig();
 final YHModConfig playerSpellCooldown=this;int get(){return 60;}}
class SpellContainer {static int casts;static String key;static LivingEntity target;
 static void castSpell(ServerPlayer p,Supplier<? extends ItemSpell> supplier,LivingEntity t,String k){
  casts++;target=t;key=k;supplier.get();}}
class GrazeHelper {static final int SPELL_TARGET_RANGE=64;static int starts;
 static LivingEntity resolved;static Vec3 getAimDirection(Player p){return new Vec3(0,0,1);}
 static boolean forbidSpellCardWithMessage(Player p){return p.forbidden;}
 static boolean forbidItemDanmaku(Player p){return p.fireLocked;}
 static LivingEntity resolveSpellTarget(Player p){return resolved;}
 static String spellCardKey(ItemStack s){return "item:gensokyo_danmaku:spell_reimu";}
 static void onPlayerSpellCast(ServerPlayer p){starts++;}
 DISPATCHER
}
interface ItemSpellCacheAccessor {List<Shot> gensokyoDanmaku$getCache();
 ArrayList<Ticker> gensokyoDanmaku$getTickers();LivingEntity gensokyoDanmaku$getTarget(ServerLevel l);}
class Shot {boolean valid;Shot(boolean v){valid=v;}boolean isValid(){return valid;}}
class Ticker {int ticks;boolean done;Object seenHolder,seenSpell;
 boolean tick(Object holder,Object spell){ticks++;seenHolder=holder;seenSpell=spell;return done;}}
class Wrappers {static Object cast(Object o){return o;}}
record PlayerHolder(Player player,Vec3 dir,ItemSpell spell,LivingEntity target) {}
class ItemSpell implements ItemSpellCacheAccessor {
 Vec3 dir=new Vec3(1,0,0),targetPos;Object holder;LivingEntity target;
 final ArrayList<Ticker> tickers=new ArrayList<>();final List<Shot> cache=new ArrayList<>();
 public void start(LivingEntity e,LivingEntity t){target=t;}
 public boolean tick(LivingEntity e){throw new AssertionError("API player holder path used");}
 public List<Shot> gensokyoDanmaku$getCache(){return cache;}
 public ArrayList<Ticker> gensokyoDanmaku$getTickers(){return tickers;}
 public LivingEntity gensokyoDanmaku$getTarget(ServerLevel l){return target!=null&&target.alive?target:null;}}
class PlayerItemSpell extends ItemSpell {CLOCK}
class SpellItem implements ISpellItem {final Supplier<ItemSpell> spell=PlayerItemSpell::new;CAST}
public class CheckNativePlayerCards {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  var p=new ServerPlayer();var card=new SpellItem();var stack=new ItemStack(card);
  p.permission=false;check(!card.castSpell(stack,p,true,true)&&SpellItemCost.attempts==0,"forbidden cast charged");
  p.permission=true;p.forbidden=true;check(!card.castSpell(stack,p,true,true),"beaten/trial cast allowed");
  p.forbidden=false;p.fireLocked=true;check(!card.castSpell(stack,p,true,true),"recovery/active-spell lock bypassed");
  p.fireLocked=false;SpellItemCost.affordable=false;
  check(!card.castSpell(stack,p,true,true)&&SpellContainer.casts==0&&p.cooldowns==0,"unpaid cast emitted");
  SpellItemCost.affordable=true;stack.singleUse=true;
  check(GrazeHelper.castSpell(p,stack),"shared dispatcher rejected native card");
  check(SpellContainer.casts==1&&GrazeHelper.starts==1&&p.cooldowns==1&&stack.count==0,"cast lifecycle missing");
  check(SpellContainer.target==null&&SpellContainer.key.equals(GrazeHelper.spellCardKey(stack)),"targetless cast/key lost");
  var target=new LivingEntity();GrazeHelper.resolved=target;int paid=SpellItemCost.attempts;
  card.castSpell(new ItemStack(card),p,false,false);
  check(SpellContainer.target==target&&SpellItemCost.attempts==paid&&p.cooldowns==1,"free/no-cooldown flags ignored");
  check(!GrazeHelper.castSpell(p,new ItemStack(new Object())),"non-card dispatched");
  var spell=new PlayerItemSpell();p.pos=new Vec3(3,4,5);spell.start(p,null);
  check(spell.targetPos.equals(new Vec3(3,5,69)),"initial targetless aim missing");
  var ticker=new Ticker();spell.tickers.add(ticker);spell.cache.add(new Shot(true));spell.cache.add(new Shot(false));
  p.pos=new Vec3(6,7,8);check(!spell.tick(p),"active ticker ended");
  check(spell.targetPos.equals(new Vec3(6,8,72)),"aim fallback did not follow caster");
  check(ticker.seenHolder instanceof PlayerHolder&&ticker.seenSpell==spell&&spell.cache.size()==1,"GD holder/cache not used");
  target.pos=new Vec3(20,30,40);spell.start(p,target);spell.tick(p);
  check(spell.targetPos.equals(new Vec3(20,31,40)),"live target not followed");
  target.alive=false;spell.tick(p);check(spell.targetPos.equals(new Vec3(6,8,72)),"dead target did not fall back");
  ticker.done=true;check(spell.tick(p)&&spell.tickers.isEmpty(),"completed ticker not removed");
  check(spell.tick(new LivingEntity()),"nonplayer clock did not terminate");
  System.out.println("PASS: native card permissions/payment/dispatch/cooldown and GD holder target/clock lifecycle");
 }
}
'''
    # CustomData's getBoolean is modeled only for the single-use contract.
    java = java.replace('boolean singleUse;', 'boolean singleUse;boolean getBoolean(String key){return singleUse;}')
    java = java.replace('DISPATCHER', dispatcher).replace('CLOCK', clock_methods).replace('CAST', cast)
    with tempfile.TemporaryDirectory(prefix='gd-native-cards-') as directory:
        path = Path(directory) / 'CheckNativePlayerCards.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'CheckNativePlayerCards'], check=True)


if __name__ == '__main__':
    main()
