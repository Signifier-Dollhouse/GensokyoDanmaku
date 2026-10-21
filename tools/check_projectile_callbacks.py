"""Execute production callback snapshots and trail/expiry dispatch with narrow world adapters.

No game launch; does not prove real rendering, packet delivery or Mixin application.
"""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku'


def local(text):
    text = re.sub(r'(?m)^(?:package|import) .*;\s*', '', text)
    text = re.sub(r'@Nullable\s*', '', text)
    return re.sub(r'(?:dev\.xkmc\.danmakuapi\.content\.entity\.)', '', text)


def main():
    context = local((JAVA / 'content/spell/runtime/ProjectileCallbackContext.java').read_text('utf-8'))
    context = context.replace('public record ProjectileCallbackContext', 'record ProjectileCallbackContext')
    support = (JAVA / 'content/entity/danmaku/RuntimeDanmakuSupport.java').read_text('utf-8')
    support = 'class RuntimeDanmakuSupport {\n' + support[support.index('\tstatic void runNaturalExpiry'):]
    java = r'''
import java.util.*;
record Vec3(double x,double y,double z) {
 static final Vec3 ZERO=new Vec3(0,0,0);
 Vec3 add(double a,double b,double c){return new Vec3(x+a,y+b,z+c);}
 Vec3 add(Vec3 v){return add(v.x,v.y,v.z);}
 Vec3 scale(double s){return new Vec3(x*s,y*s,z*s);}
 double lengthSqr(){return x*x+y*y+z*z;} double length(){return Math.sqrt(lengthSqr());}
 Vec3 normalize(){return scale(1/length());}
}
class Entity {}
class Level {boolean client;boolean isClientSide(){return client;}}
class SimplifiedProjectile extends Entity {
 int tickCount; Vec3 pos=new Vec3(3,4,5),vel=new Vec3(1,0,0);
 final Level world=new Level();
 Vec3 position(){return pos;} Vec3 getDeltaMovement(){return vel;} Level level(){return world;}
}
class DanmakuBulletEntity extends SimplifiedProjectile {int lifetime(){return 100;}}
class ItemBulletEntity extends DanmakuBulletEntity {float scale(){return 7;}}
class RuntimeDanmakuLaserEntity extends SimplifiedProjectile {
 double wall=-1; float getBbHeight(){return 2;} double getLength(){return 20;}
 Vec3 getForward(){return new Vec3(0,0,1);} double wallDistance(){return wall;}
}
record DanmakuColor(int argb){static final DanmakuColor WHITE=new DanmakuColor(-1);}
class DanmakuEntityHelper {
 static final Map<SimplifiedProjectile,ProjectileData> DATA=new IdentityHashMap<>();
 static ProjectileData get(SimplifiedProjectile p){return DATA.get(p);}
 static class ProjectileData {
  float visualScale=2;double callbackLifetime=60,callbackSpread=45;DanmakuColor color=new DanmakuColor(0xff123456);
  DataDrivenTrailAction onTrail,onExpiry;int trailInterval=3;
 }
}
class DataDrivenTrailAction {
 List<ProjectileCallbackContext> events=new ArrayList<>();
 boolean hasRuntimeContext(){return true;} Object cachedHolder(){return null;}
 void execute(Object holder,ProjectileCallbackContext c){events.add(c);}
}
class SpellHitContext {
 Optional<ProjectileCallbackContext> callbackContext(){return Optional.empty();}
 Vec3 incomingVelocity(){return Vec3.ZERO;} Vec3 movementStart(){return Vec3.ZERO;}
 Vec3 movementEnd(){return Vec3.ZERO;} Vec3 hitPosition(){return Vec3.ZERO;}
 Vec3 hitNormal(){return null;} Entity hitEntity(){return null;} SimplifiedProjectile source(){return null;}
}
CONTEXT
SUPPORT
public class CheckProjectileCallbacks {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static DanmakuEntityHelper.ProjectileData attach(SimplifiedProjectile p){
  var d=new DanmakuEntityHelper.ProjectileData();d.onTrail=new DataDrivenTrailAction();d.onExpiry=new DataDrivenTrailAction();
  DanmakuEntityHelper.DATA.put(p,d);return d;
 }
 public static void main(String[] args){
  var bullet=new ItemBulletEntity();var data=attach(bullet);
  for(int i=1;i<=7;i++){bullet.tickCount=i;RuntimeDanmakuSupport.runTrailBeforeMove(bullet);}
  check(data.onTrail.events.size()==2,"trail interval count");
  check(data.onTrail.events.get(0).sourceAge()==3 && data.onTrail.events.get(1).sourceAge()==6,"trail fired a tick early");
  var c=data.onTrail.events.getFirst();
  check(c.sourceSize()==2 && c.sourceSpread()==45 && c.sourceLifetime()==60,"spawn metadata lost");
  check(c.sourceRemainingLifetime()==57 && c.sourceColor().equals(data.color),"remaining lifetime/color lost");
  check(c.laserStart()==null && c.movementEnd().equals(new Vec3(4,4,5)),"point geometry changed");
  bullet.tickCount=9;
  RuntimeDanmakuSupport.runTrailForFlight(bullet,new Vec3(1,2,3),new Vec3(0,0,2),new Vec3(4,5,6));
  var planned=data.onTrail.events.getLast();
  check(planned.position().equals(new Vec3(1,2,3))&&planned.movementStart().equals(new Vec3(1,2,3))
    &&planned.movementEnd().equals(new Vec3(4,5,6)),"post-move trail lost planned flight geometry");
  check(planned.sourceVelocity().equals(new Vec3(0,0,2)),"post-move trail lost incoming velocity");
  var beam=new RuntimeDanmakuLaserEntity();var laserData=attach(beam);beam.tickCount=3;beam.vel=Vec3.ZERO;beam.wall=8;
  RuntimeDanmakuSupport.runTrailBeforeMove(beam);var l=laserData.onTrail.events.getFirst();
  check(l.sourceDirection().equals(new Vec3(0,0,1)),"stationary laser lost facing");
  check(l.position().equals(new Vec3(3,5,5)) && l.laserStart().equals(l.position()),"laser hook not at beam anchor");
  check(l.laserEnd().equals(new Vec3(3,5,25)) && l.laserClippedEnd().equals(new Vec3(3,5,13)),"laser endpoints lost");
  check(l.sourceLifetime()==60 && l.sourceRemainingLifetime()==57,"laser metadata became zero");
  RuntimeDanmakuSupport.runNaturalExpiry(beam);var e=laserData.onExpiry.events.getFirst();
  check(e.kind()==ProjectileCallbackContext.Kind.EXPIRY && e.laserEnd().equals(l.laserEnd()),"expiry lost beam geometry");
  beam.wall=-1;beam.tickCount=6;RuntimeDanmakuSupport.runTrailBeforeMove(beam);
  var full=laserData.onTrail.events.getLast();check(full.laserEnd().equals(full.laserClippedEnd()),"unclipped laser end");
  var preview=new RuntimeDanmakuLaserEntity();preview.world.client=true;preview.tickCount=3;preview.vel=Vec3.ZERO;preview.wall=8;
  var previewData=attach(preview);RuntimeDanmakuSupport.runTrailBeforeMove(preview);
  RuntimeDanmakuSupport.runTrailForFlight(preview,Vec3.ZERO,Vec3.ZERO,Vec3.ZERO);
  check(previewData.onTrail.events.isEmpty(),"live client ran authoritative trail");
  RuntimeDanmakuSupport.runPreviewTrailBeforeMove(preview);var p=previewData.onTrail.events.getFirst();
  check(p.position().equals(l.position())&&p.laserEnd().equals(l.laserEnd())&&p.laserClippedEnd().equals(l.laserClippedEnd()),"preview/live laser trail geometry diverged");
  int before=laserData.onTrail.events.size();RuntimeDanmakuSupport.runPreviewTrailBeforeMove(beam);
  check(laserData.onTrail.events.size()==before,"editor path ran on server");
  System.out.println("PASS: trail age/interval; spawn size/spread/lifetime/color; stationary laser direction/anchor/endpoints; expiry geometry");
 }
}
'''.replace('CONTEXT', context).replace('SUPPORT', support)
    with tempfile.TemporaryDirectory(prefix='gd-projectile-callback-') as folder:
        source = Path(folder) / 'CheckProjectileCallbacks.java'
        source.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', folder, str(source)], check=True)
        subprocess.run(['java', '-cp', folder, 'CheckProjectileCallbacks'], check=True)


if __name__ == '__main__':
    main()
