"""Execute production bullet collision/hold code against narrow world/API adapters.

Tests behavior, not actual packet codecs, Mixin application or game rendering.
"""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1] / 'src/main/java/vibe/liteming/gensokyodanmaku'


def source(name):
    s = (ROOT / name).read_text(encoding='utf-8')
    for prefix in ('vibe.liteming.gensokyodanmaku.content.capability.',
                   'vibe.liteming.gensokyodanmaku.content.spell.action.',
                   'dev.xkmc.fastprojectileapi.entity.', 'net.minecraft.world.entity.',
                   'net.minecraft.world.phys.', 'net.minecraft.network.', 'net.minecraft.nbt.',
                   'net.minecraft.util.',
                   'net.minecraft.server.level.', 'dev.xkmc.fastprojectileapi.collision.',
                   'vibe.liteming.gensokyodanmaku.content.spell.definition.'):
        s = s.replace(prefix, '')
    s = re.sub(r'(?m)^(?:package|import) .+;\s*', '', s)
    return s.replace('public class ', 'class ').replace('public final class ', 'final class ')


def main():
    production = '\n'.join(source(n) for n in (
        'content/entity/danmaku/RuntimeDanmakuBulletEntity.java',
        'content/entity/danmaku/BulletFlight.java',
        'content/entity/danmaku/RetainedDanmakuOwner.java',
        'content/spell/runtime/SpellHitContext.java',
        'content/spell/physics/DanmakuBounceResolver.java',
        'content/spell/physics/HitHoldMover.java',
        'content/spell/mover/CollisionRebasableMover.java',
    )).replace('public interface CollisionRebasableMover', 'interface CollisionRebasableMover').replace(
        'public interface RetainedDanmakuOwner', 'interface RetainedDanmakuOwner')
    java = r'''
import java.util.*;
interface SpellProjectileTargets {}
@interface SerialClass {} @interface SerialField {} @interface Nullable {}
class Vec3 {
 final double x,y,z; static final Vec3 ZERO=new Vec3(0,0,0);
 Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
 Vec3 add(Vec3 v){return add(v.x,v.y,v.z);} Vec3 add(double a,double b,double c){return new Vec3(x+a,y+b,z+c);}
 Vec3 subtract(Vec3 v){return add(v.scale(-1));} Vec3 scale(double s){return new Vec3(x*s,y*s,z*s);}
 double dot(Vec3 v){return x*v.x+y*v.y+z*v.z;} double lengthSqr(){return dot(this);}
 double length(){return Math.sqrt(lengthSqr());} Vec3 normalize(){return length()<1e-8?ZERO:scale(1/length());}
 double distanceToSqr(Vec3 v){return subtract(v).lengthSqr();}
}
class Level { List<Player> players(){return List.of();} boolean client; BlockHitResult block;boolean loaded=true;
 Vec3 rayStart,rayEnd;
 boolean isClientSide(){return client;}boolean hasChunk(int x,int z){return loaded;}
 BlockHitResult clip(ClipContext c){rayStart=c.start;rayEnd=c.end;return block==null?new BlockHitResult(c.end,null,HitResult.Type.MISS):block;}}
class ServerLevel extends Level {final List<Entity> entities=new ArrayList<>();}
record BlockPos(int getX,int getZ) {}
class ClipContext {enum Block {COLLIDER}enum Fluid {NONE}final Vec3 start,end;
 ClipContext(Vec3 s,Vec3 e,Block b,Fluid f,Object p){start=s;end=e;}}
record AABB(Vec3 center,double radius){AABB expandTowards(Vec3 v){return this;}AABB inflate(double r){return this;}}
interface IEntityCache {List<Entity> foreach(AABB b,java.util.function.Predicate<Entity> predicate);}
class EntityStorageCache {static IEntityCache get(ServerLevel l){return (box,filter)->l.entities.stream().filter(filter).toList();}}
interface EntityCachingUser {UserCache entityCache();LivingEntity self();}
class UserCache {IEntityCache get(ServerLevel l,LivingEntity e){return EntityStorageCache.get(l);}}
class EntityStorageHelper {static boolean isTicking(ServerLevel l,Entity e){return true;}}
class ProjectileHitHelper {
 static Vec3 checkHit(Entity e,AABB box,Vec3 start,Vec3 end){
  Vec3 delta=end.subtract(start);double t=delta.lengthSqr()<1e-9?0:Math.max(0,Math.min(1,e.position().subtract(start).dot(delta)/delta.lengthSqr()));
  Vec3 point=start.add(delta.scale(t));return point.distanceToSqr(box.center())<=box.radius()*box.radius()?point:null;
 }
}
class Entity {
 Vec3 pos=Vec3.ZERO,vel=Vec3.ZERO; UUID uuid=UUID.randomUUID();
 Vec3 position(){return pos;} Vec3 getDeltaMovement(){return vel;} void setPos(Vec3 v){pos=v;}
 void setDeltaMovement(Vec3 v){vel=v;} float getBbHeight(){return 2;} boolean isAlive(){return true;}
 boolean isRemoved(){return false;} UUID getUUID(){return uuid;}
}
class LivingEntity extends Entity {} class Player extends LivingEntity {Level level(){return new ServerLevel();}}
class Mob extends LivingEntity { LivingEntity getTarget(){return null;} }
class EntityType<T> {}
class RegistryFriendlyByteBuf {} class CompoundTag {} interface NumberProvider {}
class DanmakuColorAnimation {record Resolved(int mode,float period,float hueOffset,float saturation,float brightness,float alpha){static final int HUE_CYCLE=1;}}
class Mth {static int hsvToRgb(float h,float s,float b){return java.awt.Color.HSBtoRGB(h,s,b)&0xffffff;}}
class ProjectileVisualScale {
 float value=1;void configure(float v,NumberProvider f){value=v;}
 boolean update(int age,Object random){return false;}float current(){return value;}
}
class ProjectileModel {}
class SimplifiedProjectile extends Entity {}
record ProjectileMovement(Vec3 vec,Vec3 rot){static ProjectileMovement of(Vec3 v){return new ProjectileMovement(v,Vec3.ZERO);}}
record MoverInfo(int tickCount,Vec3 pos,Vec3 velocity,Entity entity) {}
abstract class DanmakuMover {abstract ProjectileMovement move(MoverInfo info);}
class ItemBulletEntity extends SimplifiedProjectile {
 float damage;
 final Level level;Entity owner;int tickCount,life=10;float xOld,yOld,zOld;boolean valid=true;
 Object random=new Object();void refreshDimensions(){}float scale(){return 1;}
 void baseTick(){} void updateRotation(Vec3 v){}BlockPos blockPosition(){return new BlockPos((int)pos.x,(int)pos.z);}
 float getBbWidth(){return .1f;}float grazeRange(){return .1f;}
 AABB getBoundingBox(){return new AABB(pos,.1);}AABB alterHitBox(Entity e,float radius,float graze){return new AABB(e.position(),radius+graze);}
 void doGraze(Player p){}protected ProjectileMovement updateVelocity(Vec3 velocity,Vec3 position){return mover==null?ProjectileMovement.of(velocity):mover.move(new MoverInfo(tickCount,position,velocity,this));}
 void onHit(HitResult hit){if(hit instanceof BlockHitResult b)onHitBlock(b);else if(hit instanceof EntityHitResult e)onHitEntity(e);}
 public void readSpawnData(RegistryFriendlyByteBuf b){}public void readAdditionalSaveData(CompoundTag t){}
 DanmakuMover mover;Runnable collision;int legacyExpiry;
 ItemBulletEntity(EntityType<?> t,Level l){level=l;} ItemBulletEntity(EntityType<?> t,LivingEntity o,Level l){this(t,l);owner=o;}
 Level level(){return level;} Entity getOwner(){return owner;} void setOwner(Entity entity){if(entity!=null)owner=entity;} boolean isAddedToLevel(){return false;} int getId(){return 1;}
 void setup(float d,int l,boolean b,boolean e,Vec3 v){damage=d;life=l;vel=v;}
 int lifetime(){return life;} boolean isValid(){return valid&&tickCount<lifetime();}
 boolean checkBlockHit(){return true;} boolean canHitEntity(Entity e){return true;}
 void markErased(boolean kill){valid=false;} void setXRot(float f){} void setYRot(float f){} void setOldPosAndRot(){}
 void tick(){if(collision!=null)collision.run();if(tickCount>=lifetime()){projectileMove();terminate();markErased(false);return;}projectileMove();}
 protected void projectileMove(){if(mover!=null)vel=mover.move(new MoverInfo(tickCount,pos,vel,this)).vec();pos=pos.add(vel);}
 protected void terminate(){legacyExpiry++;} public void onHitEntity(EntityHitResult r){} protected void onHitBlock(BlockHitResult r){}
}
interface HitResult {enum Type {MISS,BLOCK,ENTITY}Type getType();}
record EntityHitResult(Entity getEntity,Vec3 getLocation) implements HitResult {public Type getType(){return Type.ENTITY;}}
record Normal(int getX,int getY,int getZ) {} record Direction(Normal getNormal) {}
record BlockHitResult(Vec3 getLocation,Direction getDirection,HitResult.Type getType) implements HitResult {
 BlockHitResult(Vec3 pos,Direction dir){this(pos,dir,HitResult.Type.BLOCK);}}
class GrazeHelper {static boolean isUntargetedPlayerSpellTarget(Player p,LivingEntity e){return true;}}
class GrazeCapability {static final GrazeCapability HOLDER=new GrazeCapability();GrazeCapability get(Object p){return this;} boolean canPlayerDanmakuHit(Entity e){return true;}}
enum HitBehavior {CONTINUE,DISCARD,EXPIRE}
class DanmakuEntityHelper {
 static final Map<Entity,ProjectileData> data=new IdentityHashMap<>();static ProjectileData get(Entity e){return data.get(e);}
 static class ProjectileData { Hook onHitEntity,onHitBlock,onExpiry;HitBehavior hitBehaviorEntity=HitBehavior.CONTINUE,hitBehaviorBlock=HitBehavior.CONTINUE; }
}
class Hook {
 java.util.function.Consumer<SpellHitContext> action;Hook(java.util.function.Consumer<SpellHitContext> a){action=a;}
 boolean hasRuntimeContext(){return true;}void executeBlockHit(SpellHitContext c){action.accept(c);}void executeEntityHit(SpellHitContext c){action.accept(c);}
}
class RuntimeDanmakuSupport {
 static int expiries,hits;static void runTrailBeforeMove(Object p){} static void hurtTarget(Object p,Object h){hits++;}
 static int trails;static Vec3 trailStart,trailEnd,trailVelocity;
 static void runTrailForFlight(Object p,Vec3 start,Vec3 incoming,Vec3 end){trails++;trailStart=start;trailEnd=end;trailVelocity=incoming;}
 static void runExpiry(Object p,SpellHitContext c,Object d){expiries++;}static void runNaturalExpiry(Object p){expiries++;}
 static HitBehavior fallback(DanmakuEntityHelper.ProjectileData d,boolean b){return b?d.hitBehaviorBlock:d.hitBehaviorEntity;}
 static SpellHitContext context(SimplifiedProjectile p,SpellHitContext.HitType t,Vec3 a,Vec3 b,Vec3 c,Vec3 n,Vec3 v,Entity e){return new SpellHitContext(p,t,a,b,c,n,v,e);}
}
class CardHolder {} class SpellDefinition {}
interface SpellAction {void execute(SpellContext c);}
class SpellContext {
 SpellContext(CardHolder h,SpellDefinition d,SpellRuntime r,Object difficulty,SpellHitContext c,ProjectileCallbackContext p){}
 Object difficulty(){return null;}void executeList(List<SpellAction> list){for(var a:list)a.execute(this);}
}
class SpellRuntime {
 int tick;List<SpellAction> scheduled;int at;int getTotalTick(){return tick;}
 void schedulePersistentDelayed(int t,List<SpellAction> actions,CardHolder h,ProjectileCallbackContext c){at=t;scheduled=actions;}
 void release(){var actions=scheduled;scheduled=null;for(var a:actions)a.execute(new SpellContext(null,null,this,null,null,null));}
}
class ProjectileCallbackContext {
 enum Kind {HIT_BLOCK,HIT_ENTITY} static ProjectileCallbackContext fromHit(SpellHitContext c,Kind k,Object o){return new ProjectileCallbackContext();}
 static ProjectileCallbackContext laser(Object...args){return new ProjectileCallbackContext();}
}
record DanmakuBounceConfig(int maxBounces,double normalFactor,double tangentFactor,Optional<Double> outputSpeed,boolean retarget) {
 DanmakuBounceConfig sanitize(){return this;}Vec3 getTangentOffset(){return Vec3.ZERO;}
 static DanmakuBounceConfig defaults(){return new DanmakuBounceConfig(1,-1,1,Optional.empty(),false);}
}
class DanmakuMotionToClient {
 record Reset(int id,Vec3 position,Vec3 velocity,int bounces,int age,int lifetime,int kind){}
 static void send(LivingEntity host,List<RuntimeDanmakuBulletEntity> bullets){}
}
PRODUCTION
public class CheckBulletHitRuntime {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static void near(double a,double b,String m){check(Math.abs(a-b)<1e-6,m+": "+a+" != "+b);}
 static RuntimeDanmakuBulletEntity bullet(){var p=new RuntimeDanmakuBulletEntity(new EntityType<>(),new ServerLevel());p.setDeltaMovement(new Vec3(1,0,0));DanmakuEntityHelper.data.put(p,new DanmakuEntityHelper.ProjectileData());return p;}
 static BlockHitResult wall(){return new BlockHitResult(new Vec3(.5,0,0),new Direction(new Normal(-1,0,0)));}
 static void step(RuntimeDanmakuBulletEntity p){p.tickCount++;p.tick();}
 public static void main(String[] args){
  var colored=bullet();colored.setTint(0x80123456);check(colored.hasCustomTint()&&colored.getRenderTint(0)==0x80123456,"custom ARGB lost");
  colored.configureColorAnimation(new DanmakuColorAnimation.Resolved(1,120,0,1,1,.5f));
  check(colored.getRenderTint(0)==0x7fff0000,"hue/alpha start");check(colored.getRenderTint(40)==0x7f00ff00,"hue progression");
  colored.tickCount=120;check(colored.getRenderTint(0)==0x7fff0000,"hue wrap");
  var pass=bullet();pass.level.block=wall();step(pass);
  near(pass.position().x,1,"continue double integrated");check(pass.checkBlockHit(),"continue disabled all future block hooks");
  var pierce=bullet();var target=new Entity();target.pos=new Vec3(1,0,0);((ServerLevel)pierce.level).entities.add(target);
  step(pierce);step(pierce);check(RuntimeDanmakuSupport.hits==2,"permanent UUID blacklist swallowed repeated entity hits");near(pierce.position().x,2,"entity piercing stalled motion");
  var bounce=bullet();DanmakuEntityHelper.get(bounce).onHitBlock=new Hook(c->c.resolveBounce(DanmakuBounceConfig.defaults()));
  bounce.level.block=wall();step(bounce);
  near(bounce.position().x,.42,"bounce separation/extra step");near(bounce.getDeltaMovement().x,-1,"bounce velocity");check(bounce.currentBounces()==1,"bounce counter");
  var reset=bounce.takeMotionReset();check(reset!=null&&reset.kind()==0&&bounce.takeMotionReset()==null,"dirty reset not consumed once");
  var client=bullet();client.level.client=true;client.applyMotionReset(reset);near(client.position().x,bounce.position().x,"client reset position");near(client.getDeltaMovement().x,-1,"client reset velocity");
  check(!client.checkBlockHit(),"client performs useless authoritative world collision probes");
  var delayed=bullet();delayed.applyBounceState(new Vec3(.42,0,0),new Vec3(-1,0,0),1);step(delayed);
  var snapshot=delayed.takeMotionReset();near(snapshot.position().x,.42,"reset snapshot drifted before transport flush");check(snapshot.age()==0,"collision time origin changed before transport flush");
  DanmakuEntityHelper.get(bounce).hitBehaviorBlock=HitBehavior.DISCARD;step(bounce);check(!bounce.isValid(),"bounce limit ignored discard fallback");
  var held=bullet();var runtime=new SpellRuntime();int[] releases={0};
  DanmakuEntityHelper.get(held).onHitBlock=new Hook(c->c.resolveHold(20,List.of(ctx->{releases[0]++;c.resolve(SpellHitContext.HitDisposition.CONTINUE);}),new CardHolder(),runtime,new SpellDefinition()));
  held.level.block=wall();step(held);held.level.block=null;
  check(held.isHolding()&&!held.checkBlockHit()&&!held.canHitEntity(new Entity()),"held collision probes");
  var holdReset=held.takeMotionReset();client.applyMotionReset(holdReset);check(client.isHolding(),"hold not projected to client");
  for(int i=0;i<20;i++)step(held);near(held.position().x,.42,"hold drift");check(held.isValid(),"hold prematurely expired");
  runtime.release();check(releases[0]==1&&!held.isHolding(),"release body/state");check(held.lifetime()>=30,"hold consumed remaining lifetime");
  client.applyMotionReset(held.takeMotionReset());check(!client.isHolding(),"client never resumed");step(held);near(held.position().x,2,"resume trajectory");
  var killed=bullet();var r2=new SpellRuntime();DanmakuEntityHelper.get(killed).onHitBlock=new Hook(c->c.resolveHold(2,List.of(ctx->releases[0]++),new CardHolder(),r2,new SpellDefinition()));
  killed.onHitBlock(wall());killed.markErased(true);r2.release();check(releases[0]==1,"Bomb resurrected held callback");
  var expire=bullet();DanmakuEntityHelper.get(expire).hitBehaviorBlock=HitBehavior.EXPIRE;expire.life=1;expire.level.block=wall();
  // Explicit expiry before natural lifetime must not execute twice in BaseProjectile's tail.
  expire.tickCount=0;expire.tick();check(RuntimeDanmakuSupport.expiries==1,"explicit expiry missing");expire.terminate();check(RuntimeDanmakuSupport.expiries==1,"duplicate expiry");
  var natural=bullet();DanmakuEntityHelper.get(natural).onExpiry=new Hook(c->{});natural.tickCount=10;natural.tick();check(RuntimeDanmakuSupport.expiries==2,"natural expiry context missing");
  var preview=bullet();DanmakuEntityHelper.get(preview).onExpiry=new Hook(c->{});preview.runPreviewNaturalExpiry();preview.runPreviewNaturalExpiry();check(RuntimeDanmakuSupport.expiries==3,"preview expiry duplicate");
  var curved=bullet();int[] evaluations={0};curved.mover=new DanmakuMover(){
   ProjectileMovement move(MoverInfo info){evaluations[0]++;return ProjectileMovement.of(new Vec3(0,1,0));}};
  var actual=new Entity();actual.pos=new Vec3(0,.5,0);var stale=new Entity();stale.pos=new Vec3(.5,0,0);
  ((ServerLevel)curved.level).entities.addAll(List.of(stale,actual));int before=RuntimeDanmakuSupport.hits;
  DanmakuEntityHelper.get(curved).onHitEntity=new Hook(c->{check(c.hitEntity()==actual,"collision used previous velocity");near(curved.position().y,1,"callback ran before apply");
   near(c.incomingVelocity().x,0,"curve callback retained previous heading");near(c.incomingVelocity().y,1,"curve callback lost planned velocity");});
  step(curved);check(evaluations[0]==1&&RuntimeDanmakuSupport.hits==before+1,"curve evaluated twice or missed contact");
  near(RuntimeDanmakuSupport.trailVelocity.x,0,"curve trail retained previous heading");near(RuntimeDanmakuSupport.trailVelocity.y,1,"curve trail lost planned velocity");
  near(curved.level.rayEnd.y,1,"block ray used previous velocity");near(curved.position().x,0,"wrong applied curve");
  near(RuntimeDanmakuSupport.trailStart.y,0,"trail lost pre-move origin");near(RuntimeDanmakuSupport.trailEnd.y,1,"trail lost planned endpoint");
  var accelerated=bullet();accelerated.level.block=wall();accelerated.mover=new DanmakuMover(){
   ProjectileMovement move(MoverInfo info){return ProjectileMovement.of(new Vec3(2,0,0));}};
  DanmakuEntityHelper.get(accelerated).onHitBlock=new Hook(c->{near(c.incomingVelocity().x,2,"wall callback used previous or clipped speed");near(c.movementEnd().x,2,"wall callback lost untrimmed endpoint");});
  step(accelerated);near(accelerated.position().x,2,"continue failed to preserve planned endpoint");near(accelerated.getDeltaMovement().x,2,"continue restored previous speed");
  var blocked=bullet();blocked.level.block=wall();var front=new Entity();front.pos=new Vec3(.25,0,0);
  ((ServerLevel)blocked.level).entities.add(front);DanmakuEntityHelper.get(blocked).hitBehaviorBlock=HitBehavior.DISCARD;
  before=RuntimeDanmakuSupport.hits;int trails=RuntimeDanmakuSupport.trails;step(blocked);
  check(!blocked.isValid()&&RuntimeDanmakuSupport.hits==before,"block discard failed to invalidate queued entity collision");
  check(RuntimeDanmakuSupport.trails==trails,"discarded bullet emitted trailing effects");near(blocked.position().x,.5,"discard did not stop at wall");
  var unloaded=bullet();unloaded.level.loaded=false;step(unloaded);check(!unloaded.isValid(),"unloaded chunk bullet survived");
  System.out.println("PASS: continue future collisions; bounce/reset/limit; hold pin/lifetime/release/client sync; cancelled held callbacks; explicit/natural/preview expiry once");
  System.out.println("PASS: current-tick curved collision and single evaluation; apply-before-callback; original trail geometry; block invalidation; unloaded cleanup");
 }
}
'''.replace('PRODUCTION', production)
    with tempfile.TemporaryDirectory(prefix='gd-hit-runtime-') as folder:
        path = Path(folder) / 'CheckBulletHitRuntime.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', folder, str(path)], check=True)
        subprocess.run(['java', '-cp', folder, 'CheckBulletHitRuntime'], check=True)


if __name__ == '__main__':
    main()
