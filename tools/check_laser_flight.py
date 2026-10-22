"""Execute production LaserFlight against small world/collision adapters.

Checks collector geometry and state, not real broadphase, packets or rendering.
"""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def main():
    production = (ROOT / "src/main/java/vibe/liteming/gensokyodanmaku/content/entity/danmaku/LaserFlight.java").read_text("utf-8")
    production = re.sub(r"(?m)^(?:package|import) .+;\s*", "", production)
    java = r'''
import java.util.*;
class Vec3 {
 final double x,y,z;static final Vec3 ZERO=new Vec3(0,0,0);
 Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
 Vec3 add(Vec3 v){return add(v.x,v.y,v.z);}Vec3 add(double x,double y,double z){return new Vec3(this.x+x,this.y+y,this.z+z);}
 Vec3 subtract(Vec3 v){return add(-v.x,-v.y,-v.z);}Vec3 scale(double s){return new Vec3(x*s,y*s,z*s);}
 double dot(Vec3 v){return x*v.x+y*v.y+z*v.z;}double lengthSqr(){return dot(this);}
 static Vec3 directionFromRotation(float pitch,float yaw){double p=Math.toRadians(pitch),y=Math.toRadians(yaw);
  return new Vec3(-Math.sin(y)*Math.cos(p),-Math.sin(p),Math.cos(y)*Math.cos(p));}
}
class Level {}
class ServerLevel extends Level {
 final List<Entity> entities=new ArrayList<>();BlockHitResult wall;Vec3 rayStart,rayEnd;
 BlockHitResult clip(ClipContext c){rayStart=c.start;rayEnd=c.end;return wall==null?new BlockHitResult(c.end,HitResult.Type.MISS):wall;}
}
class ClipContext {enum Block {COLLIDER}enum Fluid {NONE}final Vec3 start,end;
 ClipContext(Vec3 s,Vec3 e,Block b,Fluid f,Object owner){start=s;end=e;}}
record AABB(Vec3 center,double radius) {
 AABB move(Vec3 v){return new AABB(center.add(v),radius);}AABB expandTowards(Vec3 v){return this;}AABB inflate(double r){return this;}}
class Entity {Vec3 pos=Vec3.ZERO;boolean allowed=true;Vec3 position(){return pos;}}
class Player extends Entity {}
interface IEntityCache {List<Entity> foreach(AABB box,java.util.function.Predicate<Entity> filter);}
class EntityStorageCache {static IEntityCache get(ServerLevel level){return (box,filter)->level.entities.stream().filter(filter).toList();}}
interface EntityCachingUser {UserCache entityCache();Entity self();}
class UserCache {IEntityCache get(ServerLevel level,Entity owner){return EntityStorageCache.get(level);}}
record ProjectileMovement(Vec3 vec,Vec3 rot) {}
interface HitResult {enum Type {MISS,BLOCK}Type getType();}
record BlockHitResult(Vec3 getLocation,HitResult.Type getType) implements HitResult {}
record EntityHitResult(Entity getEntity,Vec3 getLocation) {}
class LaserHitHelper {record LaserHitResult(Vec3 dst,BlockHitResult bhit,List<EntityHitResult> ehit) {}}
class ProjectileHitHelper {
 static Vec3 checkHit(Entity e,AABB box,Vec3 start,Vec3 end){Vec3 delta=end.subtract(start);
  double t=delta.lengthSqr()<1e-9?0:Math.max(0,Math.min(1,e.position().subtract(start).dot(delta)/delta.lengthSqr()));
  Vec3 point=start.add(delta.scale(t));return point.subtract(box.center()).lengthSqr()<=box.radius()*box.radius()?point:null;}
}
class RuntimeDanmakuLaserEntity extends Entity {
 final ServerLevel world=new ServerLevel();boolean block=true,entities=true;Vec3 oldVelocity=new Vec3(9,0,0);
 Level level(){return world;}Vec3 getDeltaMovement(){return oldVelocity;}float getBbHeight(){return .4f;}
 double getLength(){return 10;}float getEffectiveHitRadius(){return .1f;}float grazeRange(){return .3f;}
 boolean checkBlockHit(){return block;}boolean checkEntityHit(){return entities;}
 Entity getOwner(){return null;}boolean canHitEntity(Entity e){return e.allowed;}
 AABB getBoundingBox(){return new AABB(pos,.1);}AABB alterHitBox(Entity e,float radius,float graze){return new AABB(e.position(),radius+graze);}
}
PRODUCTION
public class CheckLaserFlight {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static void near(double actual,double expected,String message){check(Math.abs(actual-expected)<.0001,message+": "+actual);}
 public static void main(String[] args){
  var laser=new RuntimeDanmakuLaserEntity();laser.pos=new Vec3(3,0,4);var flight=new LaserFlight();
  var hit=new Entity();hit.pos=new Vec3(3,2.2,6);var behind=new Entity();behind.pos=new Vec3(3,2.2,10);
  var rejected=new Entity();rejected.pos=new Vec3(3,2.2,5);rejected.allowed=false;
  var graze=new Player();graze.pos=new Vec3(3.25,2.2,7);
  laser.world.entities.addAll(List.of(laser,hit,behind,rejected,graze));
  laser.world.wall=new BlockHitResult(new Vec3(3,2.2,8),HitResult.Type.BLOCK);
  flight.collect(laser,new ProjectileMovement(new Vec3(0,2,0),Vec3.ZERO));
  near(flight.incoming().x,0,"collector exposed previous velocity");near(flight.incoming().y,2,"collector lost planned speed");
  near(flight.start().y,0,"collector changed start");near(flight.end().y,2,"wall clipped moving anchor");
  near(laser.position().y,0,"collector applied movement prematurely");
  near(laser.world.rayStart.y,2.2,"beam ray did not use planned anchor/height");near(laser.world.rayEnd.z,14,"ray lost full beam length");
  check(flight.hit().bhit()==laser.world.wall,"wall contact missing");near(flight.hit().dst().z,8,"beam not clipped at wall");
  check(flight.hit().ehit().size()==1&&flight.hit().ehit().get(0).getEntity()==hit,"collected stale-axis, behind-wall or rejected entity");
  check(flight.grazed().equals(List.of(graze)),"graze geometry incorrect");
  laser.world.wall=null;laser.entities=false;
  flight.collect(laser,new ProjectileMovement(new Vec3(2,0,0),Vec3.ZERO));
  near(flight.incoming().x,2,"new planned movement not captured");near(flight.incoming().y,0,"previous incoming retained");
  near(flight.end().x,5,"untrimmed endpoint incorrect");
  check(flight.hit().bhit()==null&&flight.hit().ehit().isEmpty()&&flight.grazed().isEmpty(),"previous contacts leaked into next step");
  flight.collect(laser,new ProjectileMovement(Vec3.ZERO,Vec3.ZERO));
  near(flight.incoming().lengthSqr(),0,"stationary planned step fell back to stale velocity");
  flight.clearCollisionReferences();check(flight.hit()==null,"collision references retained");
  System.out.println("PASS: production laser collector planned velocity/anchor, wall clipping, hit/graze filters and per-step reset");
 }
}
'''.replace("PRODUCTION", production)
    with tempfile.TemporaryDirectory(prefix="gd-laser-flight-") as directory:
        path = Path(directory) / "CheckLaserFlight.java"
        path.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", directory, str(path)], check=True)
        subprocess.run(["java", "-cp", directory, "CheckLaserFlight"], check=True)


if __name__ == "__main__":
    main()
