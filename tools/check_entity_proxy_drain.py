"""Execute the entity proxy's production tick with world/projectile adapters.

Checks cast-loop versus draining lifetime, without Minecraft or real callbacks.
"""
from pathlib import Path
import subprocess
import tempfile
from check_spell_host_routing import method

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku/content/entity/danmaku'


def main():
    tick = method((BASE / 'EntitySpellProxyEntity.java').read_text('utf-8'), 'public void tick()')
    lifecycle = (BASE / 'SpellProxyLifecycle.java').read_text('utf-8').split('\n', 1)[1]
    lifecycle = lifecycle.replace('public final class', 'final class')
    java = r'''
class World {boolean client;boolean isClientSide(){return client;}}
class Host {boolean isAlive(){return true;}}
class Runtime {
 int casts,delayed;boolean finished,pending;
 void tick(Proxy p){casts++;}void tickDelayed(Proxy p){delayed++;}
 boolean isFinished(){return finished;}boolean hasPendingHoldActions(){return pending;}
}
class Holder {
 int bullets,ticks;
 boolean isEmpty(){return bullets==0;}
 void tickDanmaku(Proxy proxy,Host source){ticks++;if(bullets>0)bullets--;}
}
class Proxy {
 final World world=new World();final Holder danmakuHolder=new Holder();
 Runtime runtime;Host drainingSource,hostEntity,targetCache;
 int maxDuration=-1,spellTickCount;boolean valid=true,removed;
 World level(){return world;}void baseTick(){}void refreshTarget(){}
 boolean validateHost(){return valid;}void copyHostTransform(Host host){}
 void autoSelectTarget(){}void applySpellMovement(){}
 void tickDanmaku(){danmakuHolder.tickDanmaku(this,hostEntity);}
 void cleanup(){removed=true;}void discard(){removed=true;}
 TICK
}
LIFECYCLE
public class Check {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 public static void main(String[] args){
  var stopped=new Proxy();stopped.danmakuHolder.bullets=2;
  stopped.tick();check(stopped.danmakuHolder.ticks==1 && !stopped.removed,"stopped projectiles froze or proxy removed too soon");
  stopped.tick();check(stopped.removed && stopped.danmakuHolder.isEmpty(),"empty stopped proxy leaked");
  var running=new Proxy();running.runtime=new Runtime();running.danmakuHolder.bullets=3;
  running.tick();check(running.runtime.casts==1 && running.danmakuHolder.ticks==1 && !running.removed,"active cast tick changed");
  var expired=new Proxy();expired.runtime=new Runtime();expired.maxDuration=0;expired.runtime.pending=true;
  expired.tick();check(expired.runtime.casts==0 && expired.runtime.delayed==1 && !expired.removed,"persistent hold release dropped");
  expired.runtime.pending=false;expired.tick();check(expired.removed,"expired proxy leaked after hold release");
  var draining=new Proxy();draining.drainingSource=new Host();draining.runtime=new Runtime();draining.runtime.pending=true;
  draining.danmakuHolder.bullets=1;draining.tick();
  check(draining.runtime.casts==0 && draining.runtime.delayed==1 && !draining.removed,"death drain restarted cast or lost pending release");
  draining.runtime.pending=false;draining.tick();check(draining.removed,"death drain failed to finish");
  var client=new Proxy();client.world.client=true;client.tick();check(client.danmakuHolder.ticks==0 && !client.removed,"client ran server projectile holder");
  System.out.println("PASS: runtime-null drain, empty cleanup, active cast, timed persistent release, death drain and client isolation");
 }
}
'''.replace('TICK', tick).replace('LIFECYCLE', lifecycle)
    with tempfile.TemporaryDirectory(prefix='gd-entity-proxy-drain-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main()
