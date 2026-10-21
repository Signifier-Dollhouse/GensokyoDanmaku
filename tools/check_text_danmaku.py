"""Run production text action/entity/glyph code against narrow world adapters.

Checks emitted data and geometry; not a game render or real packet-codec test.
"""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1] / 'src/main/java/vibe/liteming/gensokyodanmaku'


def local(path):
    source = (ROOT / path).read_text('utf-8')
    source = re.sub(r'(?m)^(?:package|import) .*;\s*', '', source)
    source = source.replace('vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuColor', 'DanmakuColor')
    return source


def main():
    entity = local('content/entity/danmaku/TextDanmakuEntity.java').replace('public class TextDanmakuEntity', 'class TextDanmakuEntity')
    glyphs = local('util/GlyphRuns.java').replace('public final class GlyphRuns', 'final class GlyphRuns')
    action = local('content/spell/action/FireTextDanmakuAction.java').replace('public record FireTextDanmakuAction', 'record FireTextDanmakuAction')
    begin = action.index('\tpublic static final Codec<FireTextDanmakuAction> CODEC')
    end = action.index('\n\tprivate FireTextDanmakuAction copy', begin)
    # Remove only the Codec declaration; execute/copy/withX logic stays production code.
    action = action[:begin] + action[end:]
    java = r'''
import java.util.*;
@interface SerialClass {} @interface SerialField {}
class Vec3 {
 final double x,y,z;Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
 double z(){return z;}
 static final Vec3 ZERO=new Vec3(0,0,0);
 Vec3 add(double a,double b,double c){return new Vec3(x+a,y+b,z+c);}
 Vec3 add(Vec3 v){return add(v.x,v.y,v.z);} Vec3 scale(double s){return new Vec3(x*s,y*s,z*s);}
 Vec3 subtract(double a,double b,double c){return add(-a,-b,-c);}
}
class Level {boolean isClientSide(){return false;}}
class LivingEntity {Level level(){return new Level();}Vec3 position(){return Vec3.ZERO;}}
class EntityType<T> {} class CompoundTag {} class RegistryFriendlyByteBuf {} enum Pose {STANDING}
interface TraceableEntity {}
record EntityDimensions(float width,float height){EntityDimensions scale(float s){return new EntityDimensions(width*s,height*s);}}
class RuntimeDanmakuLaserEntity implements TraceableEntity {
 float length; Object mover; Object random; int prepare,start,life,end; Vec3 pos=Vec3.ZERO,dir; boolean setupLength;
 RuntimeDanmakuLaserEntity(EntityType<?> t,Level l){} RuntimeDanmakuLaserEntity(EntityType<?> t,LivingEntity owner,Level l){}
 void refreshDimensions(){} EntityDimensions getDimensions(Pose pose){return new EntityDimensions(.4f,.4f);}
 void readAdditionalSaveData(CompoundTag tag){} void readSpawnData(RegistryFriendlyByteBuf b){}
 TraceableEntity asTraceable(){return this;} boolean fullBright(){return true;} void poof(){}
 Level level(){return new Level();}Vec3 position(){return pos;}void setPos(Vec3 p){pos=p;}
 float getBbHeight(){return getDimensions(Pose.STANDING).height();}float getBbWidth(){return getBbHeight();}
 Vec3 getForward(){return dir;}void setupTime(int p,int s,int l,int e){prepare=p;start=s;life=l;end=e;}
}
class DanmakuParticleHelper {static void line(Object... args){}}
record DanmakuColor(int argb){} enum DanmakuDamageType{ABYSSAL}
class DanmakuEntityHelper {
 static final Map<Object,Data> DATA=new IdentityHashMap<>();
 static Data getOrCreate(Object p){return DATA.computeIfAbsent(p,k->new Data());}
 static class Data {DanmakuDamageType damageTypeOverride;DanmakuColor color;double callbackLifetime;float visualScale;}
}
interface NumberProvider {double get(SpellContext c);static NumberProvider constant(double v){return c->v;}}
interface SpellAction {void execute(SpellContext c);}
class SpellContext {CardHolder holder;SpellContext(CardHolder h){holder=h;}CardHolder holder(){return holder;}}
interface CardHolder {LivingEntity self();void shoot(TextDanmakuEntity p);}
interface LivingCardHolder extends CardHolder {
 default TextDanmakuEntity prepareTextDanmaku(int life,Vec3 pos,Vec3 dir,float size,String text,int color){
  var e=new TextDanmakuEntity(null,new Level());e.configureText(text,size,color);e.setPos(pos);e.dir=dir;return e;
 }
}
class TrailCardHolder implements LivingCardHolder {
 CardHolder delegate;TrailCardHolder(CardHolder h,Vec3 p,Vec3 d){delegate=h;}
 public LivingEntity self(){return delegate.self();}public void shoot(TextDanmakuEntity e){delegate.shoot(e);}
}
class AimMode {Vec3 getBaseDirection(SpellContext c,Vec3 p){return new Vec3(0,0,1);}}
class OriginConfig {Vec3 resolve(SpellContext c){return new Vec3(1,2,3);}NumberProvider rotation(){return NumberProvider.constant(0);}}
class MoverConfig {Vec3 resolveTargetPos(SpellContext c,Vec3 p){return p;}Object create(Object... args){return this;}}
class DanmakuHelper {static Orientation getOrientation(Vec3 dir){return new Orientation();}}
class Orientation {Vec3 rotateDegrees(double angle,double elev){return new Vec3(1,0,0);}}
class SpellTextResolver {static String resolve(String s,SpellContext c){return s;}}
GLYPHS
ENTITY
ACTION
public class CheckTextDanmaku implements LivingCardHolder {
 List<TextDanmakuEntity> shots=new ArrayList<>();
 public LivingEntity self(){return new LivingEntity();}public void shoot(TextDanmakuEntity e){shots.add(e);}
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void near(double a,double b,String m){check(Math.abs(a-b)<1e-5,m+": "+a+" != "+b);}
 static FireTextDanmakuAction action(String text,boolean perChar){
  return new FireTextDanmakuAction(text,0x80123456,perChar,NumberProvider.constant(40),NumberProvider.constant(.6),
   NumberProvider.constant(0),NumberProvider.constant(0),NumberProvider.constant(30),new AimMode(),new OriginConfig(),
   Optional.of(new MoverConfig()),2,3,4,Optional.of(DanmakuDamageType.ABYSSAL));
 }
 public static void main(String[] args){
  var holder=new CheckTextDanmaku();var ctx=new SpellContext(holder);action("A😀\\uE001",false).execute(ctx);
  check(holder.shots.size()==1,"whole text split");var e=holder.shots.getFirst();
  near(e.length,1.8,"unicode/private-use length");near(e.getBbHeight(),.6,"text collision size");
  check(e.text.equals("A😀\\uE001") && e.textColor==0x80123456 && !e.perChar && e.roll==30,"text/style fields lost");
  check(e.prepare==2 && e.start==3 && e.life==40 && e.end==4 && e.mover!=null,"setup/mover lost");
  var data=DanmakuEntityHelper.DATA.get(e);check(data.damageTypeOverride==DanmakuDamageType.ABYSSAL && data.color.argb()==0x80123456,"damage/color override lost");
  holder.shots.clear();action("A😀\\uE001",true).execute(ctx);
  check(holder.shots.size()==3,"per-char Unicode slots");
  var front=holder.shots.getFirst();var back=holder.shots.getLast();
  check(front.text.equals("A") && front.backText.equals("\uE001") && back.text.equals("\uE001") && back.backText.equals("A"),"backface character order");
  for(int i=0;i<3;i++){var p=holder.shots.get(i);check(p.perChar,"per-char mode lost");near(p.position().z(),3+.6*(i+.5),"glyph spacing");}
  near(FireTextDanmakuAction.computeAutoLength("😀",.4f),.4,"surrogate length");
  near(FireTextDanmakuAction.computeAutoLength("\\uE001",.4f),.4,"escaped glyph length");
  near(FireTextDanmakuAction.computeAutoLength("",-1),.05,"minimum glyph size");
  near(FireTextDanmakuAction.DEFAULT_SIZE,.4,"legacy default size");
  System.out.println("PASS: production text action/entity; Unicode slots; text/color/roll; per-char order/spacing; dimensions; setup/mover/damage");
 }
}
'''.replace('GLYPHS', glyphs).replace('ENTITY', entity).replace('ACTION', action)
    with tempfile.TemporaryDirectory(prefix='gd-text-danmaku-') as directory:
        path = Path(directory) / 'CheckTextDanmaku.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'CheckTextDanmaku'], check=True)


if __name__ == '__main__':
    main()
