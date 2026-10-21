"""Execute production driver tick and stopped-player release branches with adapters.

Checks persistent release scheduling, not Minecraft collision or network behavior.
"""
from pathlib import Path
import subprocess
import tempfile
from check_spell_host_routing import method

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku'


def main():
    driver = (BASE / 'content/spell/runtime/MobSpellDriver.java').read_text('utf-8')
    tick = method(driver, 'public boolean tick()').replace(
        'vibe.liteming.gensokyodanmaku.init.registrate.YHEffects', 'YHEffects')
    stop = method(driver, 'public void stop(boolean eraseProjectiles)').replace(
        'vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints', 'YsmSpellHints')
    getter = method(driver, 'public @Nullable SpellRuntime getSpellRuntime()').replace(
        '@Nullable ', '').replace('SpellRuntime', 'Runtime')
    proxy = (BASE / 'content/entity/danmaku/DanmakuProxyEntity.java').read_text('utf-8')
    release = method(proxy, 'if (generationStopped)').replace('SpellRuntime', 'Runtime')
    finish = method(proxy[proxy.index('// Existing virtual projectiles'):], 'if (generationStopped)')
    pending = method(proxy, 'private boolean hasPendingStoppedHolds()').replace('SpellRuntime', 'Runtime')
    setter = method(proxy, 'public void setSpellRuntime(@Nullable SpellRuntime runtime)').replace(
        '@Nullable ', '').replace('SpellRuntime', 'Runtime')
    stop_proxy = method(proxy, 'public void stopSpellRuntime(boolean eraseProjectiles)').replace('SpellRuntime', 'Runtime')
    host_source = (BASE / 'content/spell/runtime/SpellRuntimeHost.java').read_text('utf-8')
    stop_host = method(host_source, 'default void stopSpellRuntime(boolean eraseProjectiles)').replace(
        'vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints', 'YsmSpellHints').replace('SpellRuntime', 'Runtime')
    stop_proxy = stop_proxy.replace('RuntimeHost.super', 'SpellRuntimeHost.super')
    lifecycle = (BASE / 'content/entity/danmaku/SpellProxyLifecycle.java').read_text('utf-8').split('\n', 1)[1]
    lifecycle = lifecycle.replace('public final class', 'final class')
    cap = (BASE / 'content/capability/GrazeCapability.java').read_text('utf-8')
    erase = method(cap, 'protected void eraseDanmaku(Player player)').replace(
        'vibe.liteming.gensokyodanmaku.content.spell.runtime.', '')
    java = r'''
class LivingEntity {
 int tickCount=1;boolean alive=true,removed,beaten;
 boolean isAlive(){return alive;}boolean isRemoved(){return removed;}boolean hasEffect(Object effect){return beaten;}
}
class Mob extends LivingEntity {Look getLookControl(){return new Look();}static class Look{void setLookAt(LivingEntity e,float a,float b){}}}
class Player extends LivingEntity {}
class YHEffects{static final Effect BEATEN=new Effect();static class Effect{Object holder(){return this;}}}
class YsmSpellHints{static void clearRuntime(Object runtime){}}
class DrainProxy {boolean removed;boolean isRemoved(){return removed;}void cleanup(){removed=true;}}
class Runtime {
 void setPermissionLevel(int permission){}
 boolean finished=true;int remaining=2,casts,delayed;Runnable release=()->{};
 boolean isFinished(){return finished;}boolean hasPendingHoldActions(){return remaining>0;}
 void tick(Object host){casts++;}void tickDelayed(Object host){delayed++;if(remaining>0 && --remaining==0)release.run();}
}
class Holder {
 int bullets,ticks;boolean isEmpty(){return bullets==0;}
 void cleanup(LivingEntity host){bullets=0;}void tickDanmaku(LivingEntity a,LivingEntity b){ticks++;if(bullets>0)bullets--;}
}
class Driver {
 LivingEntity host=new LivingEntity(),target=new LivingEntity();Runtime runtime=new Runtime();
 final Holder danmakuHolder=new Holder();boolean active=true;Object activeTargetId;int spellTickCount,stops,syncs,erases;float spellHealth;
 DrainProxy drainingProxy;boolean hasDrainingDanmaku(){return drainingProxy!=null && !drainingProxy.isRemoved();}
 void finishOnDeath(){stop();}
 void stop(){stops++;stop(true);}void resetSpellProgress(){}void clearTemporarySpellCircle(){}
 void closeCombatSession(){}LivingEntity targetEntity(){return target;}void updateCombatSession(LivingEntity target){}
 void applySpellMovement(){}void syncSpellState(){syncs++;}void eraseDanmaku(Player player){erases++;}
 TICK
 STOP
 GETTER
}
class Proxy implements SpellRuntimeHost {
 Runtime runtime=new Runtime(),stoppedRuntime;boolean generationStopped=true,removed;final Holder danmakuHolder=new Holder();
 Object ownerPlayer;double validatedNonSpellPower;int validatedNonSpellPermission,timeoutEvaluations;boolean nonSpellLimiterBypassActive;
 void finishStoppedGeneration(){removed=true;}
 void cleanup(){removed=true;}public Runtime getRuntime(){return runtime;}
 public void eraseDanmaku(Player player){danmakuHolder.bullets=0;}
 void tick(){RELEASE FINISH timeoutEvaluations++;}
 PENDING
 SETTER
 STOP_PROXY
}
class SpellPermissionService {static int effectiveLevel(Object player){return 1;}}
interface SpellRuntimeHost {
 void eraseDanmaku(Player player);
 default Runtime getRuntime(){return null;}default void setRuntime(Runtime runtime){}
 default void clearTemporarySpellCircle(){}default void syncSpellState(){}
 STOP_HOST
}
class Native extends LivingEntity implements SpellRuntimeHost {int erases;public void eraseDanmaku(Player p){erases++;}}
class MobSpellManager {static LivingEntity caster;static Driver driver;static Driver getDriver(LivingEntity entity){return entity==caster?driver:null;}}
class Session {
 LivingEntity target;LivingEntity getTarget(Player player){return target;}
 ERASE
}
LIFECYCLE
public class Check {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  var driver=new Driver();var runtime=driver.runtime;
  check(driver.tick() && driver.stops==0 && runtime.delayed==1 && runtime.casts==0,"finished phase stopped before held release");
  runtime.release=()->driver.danmakuHolder.bullets=3;
  check(driver.tick() && driver.danmakuHolder.bullets==2,"released projectiles never ticked");
  check(driver.tick(),"driver removed before emitted projectiles finished");
  check(!driver.tick() && driver.stops==1 && runtime.casts==0,"finished runtime restarted or leaked");
  var active=new Driver();active.runtime.finished=false;
  check(active.tick() && active.runtime.casts==1 && active.runtime.delayed==0,"active runtime path changed");
  var draining=new Driver();var retainedRuntime=draining.runtime;retainedRuntime.finished=false;
  draining.stop(false);
  check(draining.getRuntime()==null && draining.runtime==retainedRuntime,"stopped runtime lost callbacks or exposed active spell");
  check(draining.tick() && retainedRuntime.delayed==1 && retainedRuntime.casts==0,"explicit stop skipped held release or restarted cast loop");
  check(!draining.tick() && retainedRuntime.delayed==2,"explicit stop leaked after release drained");
  var clearing=new Driver();clearing.danmakuHolder.bullets=2;clearing.stop(true);
  check(clearing.runtime==null && !clearing.tick() && clearing.danmakuHolder.isEmpty(),"clear stop retained callbacks or projectiles");
  var beaten=new Driver();beaten.stop(false);beaten.host.beaten=true;
  check(!beaten.tick() && beaten.runtime==null,"beaten stopped host retained pending callbacks forever");
  var player=new Proxy();player.tick();check(!player.removed && player.runtime.delayed==1,"non-spell off discarded pending release");
  player.tick();check(player.removed && player.runtime.delayed==2 && player.runtime.casts==0,"non-spell off never released or restarted pattern");
  var stopped=new Proxy();stopped.runtime=null;stopped.tick();check(stopped.removed,"null-runtime stopped proxy leaked");
  var retained=new Proxy();retained.runtime.remaining=0;retained.danmakuHolder.bullets=1;retained.tick();check(!retained.removed,"non-spell off erased in-flight bullet");
  check(retained.timeoutEvaluations==0,"stopped non-spell still ran original duration cleanup");
  var explicit=new Proxy();var explicitRuntime=explicit.runtime;explicit.setRuntime(null);explicit.setRuntime(null);
  check(explicit.runtime==null && explicit.stoppedRuntime==explicitRuntime,"explicit/repeated stop dropped callback runtime");
  explicit.tick();check(!explicit.removed && explicitRuntime.delayed==1 && explicitRuntime.casts==0,"explicit player stop failed to advance holds");
  explicit.tick();check(explicit.removed,"explicit player stop leaked after releases drained");
  var replacement=new Runtime();explicit.setRuntime(replacement);
  check(!explicit.generationStopped && explicit.stoppedRuntime==null && explicit.runtime==replacement,"new runtime retained stale stop clock");
  var fullClear=new Proxy();var cancelled=fullClear.runtime;fullClear.danmakuHolder.bullets=2;fullClear.stopRuntime(true);
  check(fullClear.removed && fullClear.runtime==null && fullClear.stoppedRuntime==null && fullClear.danmakuHolder.isEmpty() && cancelled.delayed==0,"clearing stop retained projectile/hold clock");
  var routed=new Proxy();var routedClock=routed.runtime;routed.stopRuntime(false);routed.tick();
  check(!routed.removed && routedClock.delayed==1 && routedClock.casts==0,"shared non-clearing stop dropped player callback clock");
  var session=new Session();var nativeHost=new Native();session.target=nativeHost;session.eraseDanmaku(new Player());
  check(nativeHost.erases==1,"native session erase regressed");
  MobSpellManager.caster=session.target=new LivingEntity();MobSpellManager.driver=driver;
  session.eraseDanmaku(new Player());check(driver.erases==1,"ordinary spell host missed session erase");
  session.target=null;session.eraseDanmaku(new Player());check(driver.erases==1,"missing session target erased unrelated driver");
  System.out.println("PASS: completed spell hold releases, emitted lifetime, stopped-player release/cleanup and session erase routing");
 }
}
'''.replace('STOP_PROXY', stop_proxy).replace('STOP_HOST', stop_host).replace('TICK', tick).replace('STOP', stop).replace('GETTER', getter).replace('RELEASE', release).replace('FINISH', finish).replace('ERASE', erase).replace('LIFECYCLE', lifecycle).replace('PENDING', pending).replace('SETTER', setter)
    with tempfile.TemporaryDirectory(prefix='gd-finished-spell-holds-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main()
