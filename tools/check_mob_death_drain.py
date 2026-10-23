"""Execute driver death hand-off, script routing and session retention methods.

The proxy factory/world are adapters: this does not prove NeoForge lifecycle,
real callback scheduling, packet delivery or Minecraft damage behavior.
"""
from pathlib import Path
import subprocess
import tempfile
from check_spell_host_routing import method

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku'


def main():
    source = (BASE / 'content/spell/runtime/MobSpellDriver.java').read_text('utf-8')
    signatures = (
        'public boolean hasDrainingDanmaku()',
        'public boolean keepsDeathSession()',
        'private void finishOnDeath()',
        'public void stop(boolean eraseProjectiles)',
        'public void shoot(SimplifiedProjectile danmaku)',
        'public void eraseDanmaku(@Nullable Player player)',
        'public int activeDanmakuCount()',
        'public boolean tick()',
    )
    methods = '\n'.join(method(source, signature) for signature in signatures).replace('@Nullable ', '')
    methods = methods.replace('vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints', 'YsmSpellHints').replace(
        'vibe.liteming.gensokyodanmaku.init.registrate.YHEffects', 'YHEffects')
    api = (BASE / 'compat/kubejs/YHDanmakuApi.java').read_text('utf-8')
    route = method(api, 'private static DanmakuDeathModeHolder holder(Entity entity)')
    cap = (BASE / 'content/capability/GrazeCapability.java').read_text('utf-8')
    session = method(cap, 'public boolean shouldRemove(ServerLevel sl, Player player)').replace(
        'vibe.liteming.gensokyodanmaku.content.spell.runtime.', '')
    java = r'''
import java.util.*;
class Entity {Object getType(){return "test";}int getId(){return 1;}}
class LivingEntity extends Entity {
 boolean alive=true,removed,beaten;int tickCount;
 boolean isAlive(){return alive;}boolean isRemoved(){return removed;}boolean hasEffect(Object e){return beaten;}
}
class Mob extends LivingEntity {Look getLookControl(){return new Look();}static class Look{void setLookAt(LivingEntity e,float a,float b){}}}
class Player extends LivingEntity {}
class ServerLevel {Entity getEntity(Object uuid){return null;}}
class EntityStorageHelper {static boolean isPresent(LivingEntity entity){return !entity.removed;}}
enum DanmakuDeathMode {CLEAR,DRAIN}
interface DanmakuDeathModeHolder {}
interface SpellRuntimeHost {default void shoot(SimplifiedProjectile p){throw new AssertionError("unexpected world fallback");}}
class SimplifiedProjectile {boolean erased;void markErased(boolean kill){erased=true;}}
class ItemBulletEntity extends SimplifiedProjectile {Expiry afterExpiry;static class Expiry{void setup(Object host){}}}
class RetainedDanmakuOwner {static void retain(SimplifiedProjectile p){}}
class YsmSpellHints {static void clearRuntime(Object runtime){}}
class YHEffects {static final Effect BEATEN=new Effect();static class Effect{Object holder(){return this;}}}
class SpellRuntime {
 boolean pending;int delayed,casts;
 boolean hasPendingHoldActions(){return pending;}boolean isFinished(){return false;}
 void tick(Driver host){casts++;}void tickDelayed(Driver host){delayed++;}
}
class Holder {
 int bullets;boolean isEmpty(){return bullets==0;}int activeProjectileCount(){return bullets;}
 boolean shoot(SimplifiedProjectile p){bullets++;return true;}void cleanup(LivingEntity host){bullets=0;}
 void tickDanmaku(LivingEntity host,LivingEntity source){}void erase(LivingEntity host,Player player){bullets=0;}
}
class EntitySpellProxyEntity {
 static boolean fail;static int factories;
 SpellRuntime runtime;boolean removed;int bullets,shots,erases;
 static EntitySpellProxyEntity drainRemaining(LivingEntity source,Holder holder,Driver driver,SpellRuntime runtime){
  factories++;if(fail || holder.isEmpty() && (runtime==null || !runtime.pending))return null;
  var proxy=new EntitySpellProxyEntity();proxy.runtime=runtime;proxy.bullets=holder.bullets;holder.bullets=0;return proxy;
 }
 boolean isRemoved(){return removed;}void cleanup(){removed=true;bullets=0;}
 void shoot(SimplifiedProjectile p){shots++;bullets++;}void eraseDanmaku(Player p){erases++;bullets=0;}
 int activeDanmakuCount(){return bullets;}
}
class Driver implements SpellRuntimeHost,DanmakuDeathModeHolder {
 final LivingEntity host=new LivingEntity();final Holder danmakuHolder=new Holder();SpellRuntime runtime=new SpellRuntime();
 DanmakuDeathMode deathMode=DanmakuDeathMode.CLEAR;EntitySpellProxyEntity drainingProxy;
 boolean active=true,deathHandled,controllingAi;LivingEntity retaliationTarget;
 float spellHealth;Object activeTargetId;int spellTickCount,closes;
 void stop(){stop(true);}void closeCombatSession(){closes++;}void clearTemporarySpellCircle(){}void syncSpellState(){}
 void resetSpellProgress(){}void updateCombatSession(LivingEntity target){}void applySpellMovement(){}
 LivingEntity targetEntity(){return null;}
 METHODS
}
class MobSpellManager {
 static Driver driver;static Driver getDriver(LivingEntity living){return driver!=null && driver.host==living?driver:null;}
 static boolean hasDrainingDanmaku(LivingEntity living){var d=getDriver(living);return d!=null && d.keepsDeathSession();}
}
class Api {ROUTE static DanmakuDeathModeHolder resolve(Entity entity){return holder(entity);}}
class Native extends Entity implements DanmakuDeathModeHolder {}
class Session {
 LivingEntity youkai;Object uuid;int uid;
 SESSION
}
public class Check {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  var d=new Driver();d.deathMode=DanmakuDeathMode.DRAIN;d.danmakuHolder.bullets=3;
  MobSpellManager.driver=d;var session=new Session();session.youkai=d.host;
  check(!d.keepsDeathSession(),"living caster incorrectly retained as dead session");
  d.host.alive=false;check(!session.shouldRemove(new ServerLevel(),new Player()),"session lost before manager death hand-off");
  var originalRuntime=d.runtime;check(d.tick(),"DRAIN driver removed during hand-off");
  var proxy=d.drainingProxy;
  check(proxy!=null && proxy.runtime==originalRuntime && d.runtime==null && !d.active,"runtime/holder hand-off failed");
  check(proxy.bullets==3 && d.danmakuHolder.isEmpty() && d.closes==0,"transfer erased bullets or closed combat too early");
  int factories=EntitySpellProxyEntity.factories;check(d.tick() && EntitySpellProxyEntity.factories==factories,"death hand-off repeated");
  d.shoot(new SimplifiedProjectile());check(proxy.shots==1 && proxy.bullets==4,"old callback holder did not forward to drain proxy");
  check(d.activeDanmakuCount()==4,"drain threat count lost");
  d.eraseDanmaku(new Player());check(proxy.erases==1 && proxy.bullets==0,"Bomb/session clear missed drain holder");
  proxy.removed=true;check(!d.tick() && d.closes==1,"drain completion leaked driver/session");
  check(session.shouldRemove(new ServerLevel(),new Player()),"finished drain kept dead session alive");
  var clear=new Driver();clear.danmakuHolder.bullets=3;clear.host.alive=false;
  check(!clear.tick() && clear.danmakuHolder.isEmpty() && clear.runtime==null,"default CLEAR failed");
  var pending=new Driver();pending.deathMode=DanmakuDeathMode.DRAIN;pending.runtime.pending=true;pending.host.alive=false;
  check(pending.keepsDeathSession() && pending.tick() && pending.drainingProxy.runtime.pending,"empty holder lost pending release on death");
  pending.stop(true);check(!pending.hasDrainingDanmaku(),"global clear left drain proxy active");
  var beaten=new Driver();beaten.deathMode=DanmakuDeathMode.DRAIN;beaten.runtime.pending=true;beaten.host.alive=false;
  check(beaten.tick(),"beaten setup failed");var beatenProxy=beaten.drainingProxy;beaten.host.beaten=true;
  check(!beaten.tick() && beatenProxy.removed,"recoverable beaten did not clear death drain");
  var recovering=new Driver();recovering.controllingAi=true;recovering.retaliationTarget=new LivingEntity();recovering.host.beaten=true;
  check(recovering.tick()&&!recovering.controllingAi&&recovering.retaliationTarget==null,
    "defeat kept the retaliation target and would restart combat on recovery");
  var failed=new Driver();failed.deathMode=DanmakuDeathMode.DRAIN;failed.danmakuHolder.bullets=2;failed.host.alive=false;
  EntitySpellProxyEntity.fail=true;check(!failed.tick() && failed.danmakuHolder.isEmpty(),"failed proxy spawn leaked projectiles");
  var unloaded=new Driver();unloaded.deathMode=DanmakuDeathMode.DRAIN;unloaded.host.removed=true;unloaded.danmakuHolder.bullets=1;
  check(!unloaded.tick() && unloaded.danmakuHolder.isEmpty(),"unload incorrectly started death drain");
  var nativeHost=new Native();check(Api.resolve(nativeHost)==nativeHost,"native death-mode holder routing regressed");
  MobSpellManager.driver=new Driver();check(Api.resolve(MobSpellManager.driver.host)==MobSpellManager.driver,"composed mob driver not exposed to scripts");
  try{Api.resolve(new Entity());throw new AssertionError("unsupported entity accepted");}catch(IllegalArgumentException expected){}
  System.out.println("PASS: CLEAR/DRAIN death, hand-off/session timing, original callback forwarding, Bomb, completion, spawn failure, unload and script routing");
 }
}
'''.replace('METHODS', methods).replace('ROUTE', route).replace('SESSION', session)
    with tempfile.TemporaryDirectory(prefix='gd-mob-death-drain-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main()
