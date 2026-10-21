"""Execute container cleanup/tick methods with narrow adapters, without a game."""
from pathlib import Path
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

ROOT = Path(__file__).resolve().parents[1]


def main():
    source = (ROOT/'src/main/java/vibe/liteming/gensokyodanmaku/content/spell/item/SpellContainer.java').read_text('utf-8')
    methods = '\n'.join(method(source, signature) for signature in [
        'private void clearSpellState(', 'private void clearActiveSpellCardState(',
        'private static boolean isActiveSpellCardProxy(', 'private static void erase(',
        'public boolean tick(Player player)',
        'public static void clear(ServerPlayer sp)',
        'public static void clearCombat(ServerPlayer sp)',
        'public static void clearOutsideCombat(ServerPlayer sp)',
        'public static void clearSpellCasts(ServerPlayer sp)',
        'public static void track(ServerPlayer sp, SimplifiedProjectile e, boolean combatScoped)',
    ])
    base = ROOT/'src/main/java/vibe/liteming/gensokyodanmaku'
    bullet_track = method((base/'mixin/DanmakuItemTrackingMixin.java').read_text('utf-8'), 'private static void gd$trackShot(')
    laser_track = method((base/'mixin/LaserItemTrackingMixin.java').read_text('utf-8'), 'private static void gd$trackShot(')
    java = r'''
import java.util.*;
class Player {}
class ServerPlayer extends Player {final Container data=new Container();final GrazeCapability cap=new GrazeCapability();}
class L2LibReg {
 static final L2LibReg CONDITIONAL=new L2LibReg();ServerPlayer player;
 L2LibReg type(){return this;}L2LibReg getOrCreate(ServerPlayer p){player=p;return this;}
 Container getOrCreateData(Object key,java.util.function.Supplier<Container> factory){return player.data;}
}
enum SpellCardType {NORMAL, NON_SPELL}
class SimplifiedProjectile {
 boolean valid=true; int erasures; Runnable onErase;
 boolean isValid(){return valid;}
 void markErased(boolean kill){valid=false;erasures++;if(onErase!=null)onErase.run();}
}
interface ItemSpellCacheAccessor {List<SimplifiedProjectile> gensokyoDanmaku$getCache();}
class ItemSpell implements ItemSpellCacheAccessor {
 final List<SimplifiedProjectile> shots=new ArrayList<>();boolean ended;
 public List<SimplifiedProjectile> gensokyoDanmaku$getCache(){return shots;}
 boolean tick(Player p){return ended;}
}
class DanmakuProxyEntity {
 enum EndReason {EXTERNAL_ABORT,PLAYER_CANCEL}
 SpellCardType type; boolean removed;int cleanups;
 DanmakuProxyEntity(SpellCardType t){type=t;}
 boolean isRemoved(){return removed;} boolean isGenerating(){return !removed;}
 SpellCardType cardType(){return type;}
 void cleanup(EndReason r){removed=true;cleanups++;}
}
class SpellPermissionService {static boolean allowed=true;static boolean canCast(ServerPlayer p){return allowed;}}
class GrazeCapability {
 static final GrazeCapability HOLDER=new GrazeCapability();int nonSpellClears;boolean combat;
 GrazeCapability get(ServerPlayer p){return p.cap;}void clearActiveNonSpellCard(){nonSpellClears++;}
 boolean isInDanmakuCombat(){return combat;}
}
class BulletTracking {BULLET_TRACK}
class LaserTracking {LASER_TRACK}
class Container {
 static final Object SPELL=new Object();
 List<ItemSpell> spells=new ArrayList<>();List<SimplifiedProjectile> cache=new ArrayList<>();
 List<SimplifiedProjectile> combatItemCache=new ArrayList<>(),ambientItemCache=new ArrayList<>();
 List<DanmakuProxyEntity> proxies=new ArrayList<>();String activeSpellCardKey="card";int spellBarMax=10;Object lockPos=new Object();
 void endSpellBar(Player p){spellBarMax=0;}
 METHODS
}
public class CheckItemSpellLifecycle {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void call(Container c,String name,ServerPlayer p)throws Exception{
  var method=Container.class.getDeclaredMethod(name,ServerPlayer.class,DanmakuProxyEntity.EndReason.class);
  method.setAccessible(true);method.invoke(c,p,DanmakuProxyEntity.EndReason.EXTERNAL_ABORT);
 }
 public static void main(String[] args)throws Exception{
  var p=new ServerPlayer();
  for(Class<?> bridge:List.of(BulletTracking.class,LaserTracking.class)){
   var owner=new ServerPlayer();var other=new ServerPlayer();
   var ambient=new SimplifiedProjectile();var combat=new SimplifiedProjectile();
   var track=bridge.getDeclaredMethod("gd$trackShot",ServerPlayer.class,SimplifiedProjectile.class);track.setAccessible(true);
   track.invoke(null,owner,ambient);owner.cap.combat=true;track.invoke(null,owner,combat);
   check(owner.data.ambientItemCache.equals(List.of(ambient))&&owner.data.combatItemCache.equals(List.of(combat)),"shot scope not captured at emission");
   check(other.data.ambientItemCache.isEmpty()&&other.data.combatItemCache.isEmpty(),"shot ownership leaked to another player");
   Container.clearOutsideCombat(owner);check(!ambient.valid&&combat.valid,"combat entry erased combat shot or left ambient shot");
   var laterAmbient=new SimplifiedProjectile();owner.cap.combat=false;track.invoke(null,owner,laterAmbient);
   Container.clearCombat(owner);check(!combat.valid&&laterAmbient.valid,"combat cleanup ignored emission scope");
  }
  for(String scope:List.of("clear","clearCombat","clearOutsideCombat","clearSpellCasts")){
   var owner=new ServerPlayer();var data=owner.data;
   var combat=new SimplifiedProjectile();var ambient=new SimplifiedProjectile();
   var proxy=new DanmakuProxyEntity(SpellCardType.NORMAL);
   data.combatItemCache.add(combat);data.ambientItemCache.add(ambient);data.proxies.add(proxy);
   Container.class.getDeclaredMethod(scope,ServerPlayer.class).invoke(null,owner);
   check(combat.valid==(scope.equals("clearOutsideCombat")||scope.equals("clearSpellCasts")),scope+" wrong combat item domain");
   check(ambient.valid==(!scope.equals("clear")&&!scope.equals("clearOutsideCombat")),scope+" wrong ambient item domain");
   check(proxy.removed==!scope.equals("clearOutsideCombat"),scope+" wrong spell output domain");
  }
  for(String name:List.of("clearSpellState","clearActiveSpellCardState")){
   var c=new Container();var spell=new ItemSpell();var shot=new SimplifiedProjectile();
   spell.shots.add(shot);c.spells.add(spell);var loose=new SimplifiedProjectile();c.cache.add(loose);
   var card=new DanmakuProxyEntity(SpellCardType.NORMAL);var non=new DanmakuProxyEntity(SpellCardType.NON_SPELL);
   c.proxies.add(card);c.proxies.add(non);var ambient=new SimplifiedProjectile();c.ambientItemCache.add(ambient);
   call(c,name,p);
   check(!shot.valid&&shot.erasures==1&&spell.shots.isEmpty(),name+" left active ItemSpell output alive");
   check(!loose.valid&&c.cache.isEmpty()&&c.spells.isEmpty(),name+" left residual output");
   check(card.removed&&c.activeSpellCardKey==null&&c.spellBarMax==0,name+" left spell state");
   check(ambient.valid,name+" erased unrelated item projectile");
   check(non.removed==name.equals("clearSpellState"),name+" used wrong non-spell domain");
  }
  var c=new Container();var spell=new ItemSpell();spell.ended=true;var shot=new SimplifiedProjectile();
  spell.shots.add(shot);c.spells.add(spell);
  check(!c.tick(p)&&c.spells.isEmpty()&&c.cache.contains(shot)&&shot.valid,"natural completion lost live output ownership");
  call(c,"clearSpellState",p);check(!shot.valid,"completed spell output escaped later clear");
  c=new Container();spell=new ItemSpell();shot=new SimplifiedProjectile();spell.shots.add(shot);c.spells.add(spell);
  SpellPermissionService.allowed=false;check(c.tick(p)&&!shot.valid,"permission revocation leaked active output");
  // Erasure may append newly spawned projectiles to the same list. Do not iterate
  // that mutable list or silently drop the newly registered output.
  var reactive=new Container();var first=new SimplifiedProjectile();var spawned=new SimplifiedProjectile();
  first.onErase=()->reactive.cache.add(spawned);reactive.cache.add(first);
  call(reactive,"clearSpellState",p);
  check(first.erasures==1&&spawned.valid&&reactive.cache.contains(spawned),"reentrant erasure corrupted output tracking");
  System.out.println("PASS: active/natural ItemSpell output ownership, clear domains, permission revocation and reentrant erase");
 }
}
'''.replace('METHODS', methods.replace('SpellContainer', 'Container'))
    java = java.replace('BULLET_TRACK', bullet_track.replace('SpellContainer', 'Container'))
    java = java.replace('LASER_TRACK', laser_track.replace('SpellContainer', 'Container'))
    with tempfile.TemporaryDirectory(prefix='gd-item-lifecycle-') as directory:
        path = Path(directory)/'CheckItemSpellLifecycle.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'CheckItemSpellLifecycle'], check=True)


if __name__ == '__main__':
    main()
