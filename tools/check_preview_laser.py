"""Execute actual preview laser policy/snapshot methods with narrow adapters (no game).

This checks center-line geometry, CONTINUE projection cleanup and callback geometry,
not Minecraft rendering or world collision integration.
"""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def method(source, name):
    match = re.search(r'\tprivate [^\n]*\b' + name + r'\(', source)
    start = match.start()
    brace = source.index('{', start)
    depth = 1
    end = brace + 1
    while depth:
        depth += (source[end] == '{') - (source[end] == '}')
        end += 1
    return source[start:end]


def main():
    source = (ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku/content/spell/preview/PreviewCardHolder.java').read_text('utf-8')
    methods = '\n'.join(method(source, name) for name in [
        'shouldProbeBlock', 'passPreviewLaserThroughBlocks', 'previewBeamStart',
        'createPreviewLaserHitContext', 'createPreviewLaserExpiryContext'])
    methods = methods.replace('vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity', 'RuntimeDanmakuLaserEntity')
    methods = methods.replace('vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior', 'HitBehavior')
    methods = methods.replace('dev.xkmc.fastprojectileapi.entity.BaseProjectile', 'BaseProjectile')
    java = r'''
import java.util.*;
record Vec3(double x,double y,double z){
 Vec3 add(double a,double b,double c){return new Vec3(x+a,y+b,z+c);}
 Vec3 add(Vec3 v){return add(v.x,v.y,v.z);}Vec3 scale(double s){return new Vec3(x*s,y*s,z*s);}
 double length(){return Math.sqrt(x*x+y*y+z*z);}
}
class Entity{} class SimplifiedProjectile extends Entity{}
class BaseProjectile extends SimplifiedProjectile{boolean checkBlockHit(){return true;}}
class ItemBulletEntity extends BaseProjectile {boolean isHolding(){return false;}}
class ItemLaserEntity extends SimplifiedProjectile {
 double xOld=1,yOld=2,zOld=3,earlyTerminate=8;Vec3 pos=new Vec3(3,4,5);
 Vec3 position(){return pos;}float getBbHeight(){return 2;}double getLength(){return 20;}
 Vec3 getForward(){return new Vec3(0,0,1);}Vec3 getDeltaMovement(){return new Vec3(1,0,0);}
}
class RuntimeDanmakuLaserEntity extends ItemLaserEntity {double wall=8;void applyWallProjection(double d){wall=d;}}
enum HitBehavior {CONTINUE,DISCARD,EXPIRE}
class DanmakuEntityHelper {
 static final Map<SimplifiedProjectile,Data> DATA=new IdentityHashMap<>();static Data get(SimplifiedProjectile p){return DATA.get(p);}
 static class Data{Object onHitBlock;HitBehavior hitBehaviorBlock=HitBehavior.CONTINUE;}
}
class PreviewTarget {enum HitType{ENTITY,BLOCK}}
record PreviewHit(PreviewTarget.HitType type,Vec3 position,Vec3 normal){}
record ProjectileCallbackContext(Vec3 anchor,Vec3 movementStart,Vec3 movementEnd,Vec3 laserStart,Vec3 laserEnd,Vec3 clipped,Vec3 hook){
 enum Kind {EXPIRY}
 static ProjectileCallbackContext laser(Kind k,ItemLaserEntity source,Vec3 a,Vec3 v,Vec3 ms,Vec3 me,Vec3 dir,double speed,Vec3 start,Vec3 end,Vec3 clip,Vec3 hit,Vec3 normal,Entity entity){
  return new ProjectileCallbackContext(a,ms,me,start,end,clip,a);
 }
 ProjectileCallbackContext asExpiry(Vec3 p,Vec3 v){return new ProjectileCallbackContext(anchor,movementStart,movementEnd,laserStart,laserEnd,clipped,p);}
}
record SpellHitContext(Vec3 anchor,Vec3 movementStart,Vec3 movementEnd,Vec3 start,Vec3 end,Vec3 clipped,Vec3 hit){
 enum HitType {ENTITY,BLOCK}
 static SpellHitContext laserHit(ItemLaserEntity source,HitType type,Vec3 a,Vec3 v,Vec3 ms,Vec3 me,Vec3 dir,Vec3 start,Vec3 end,Vec3 clip,Vec3 hit,Vec3 normal,Entity entity){
  return new SpellHitContext(a,ms,me,start,end,clip,hit);
 }
}
public class CheckPreviewLaser {
 static class PreviewLaserState{boolean blockPassThrough;}
 final Map<ItemLaserEntity,PreviewLaserState> states=new IdentityHashMap<>();
 PreviewLaserState getLaserState(ItemLaserEntity p){return states.computeIfAbsent(p,k->new PreviewLaserState());}
 ItemBulletEntity bulletState(ItemBulletEntity b){return b;}Entity targetEntity(){return new Entity();}
METHODS
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  var preview=new CheckPreviewLaser();var laser=new RuntimeDanmakuLaserEntity();var state=preview.getLaserState(laser);
  check(previewBeamStart(laser).equals(new Vec3(3,5,5)),"beam starts at feet");
  check(!preview.shouldProbeBlock(laser),"no-hook CONTINUE still clips");
  var data=new DanmakuEntityHelper.Data();DanmakuEntityHelper.DATA.put(laser,data);data.onHitBlock=new Object();
  check(preview.shouldProbeBlock(laser),"block callback not probed");
  var hit=new PreviewHit(PreviewTarget.HitType.BLOCK,new Vec3(3,5,13),new Vec3(0,0,-1));
  var ctx=preview.createPreviewLaserHitContext(laser,hit);
  check(ctx.anchor().equals(new Vec3(3,5,5))&&ctx.start().equals(ctx.anchor()),"hit anchor off center");
  check(ctx.movementStart().equals(new Vec3(1,3,3))&&ctx.movementEnd().equals(ctx.anchor()),"movement anchors off center");
  check(ctx.end().equals(new Vec3(3,5,25))&&ctx.clipped().equals(hit.position()),"hit beam endpoints lost");
  var expiry=preview.createPreviewLaserExpiryContext(laser,previewBeamStart(laser),laser.getDeltaMovement());
  check(expiry.clipped().equals(hit.position())&&expiry.hook().equals(ctx.anchor()),"expiry lost clip/anchor");
  passPreviewLaserThroughBlocks(laser,state);
  check(laser.earlyTerminate==-1&&laser.wall==-1&&!preview.shouldProbeBlock(laser),"CONTINUE did not clear both clip paths");
  var full=preview.createPreviewLaserExpiryContext(laser,previewBeamStart(laser),laser.getDeltaMovement());
  check(full.laserEnd().equals(full.clipped()),"continued expiry still clipped");
  var clipped=new RuntimeDanmakuLaserEntity();var fallback=new DanmakuEntityHelper.Data();fallback.hitBehaviorBlock=HitBehavior.DISCARD;
  DanmakuEntityHelper.DATA.put(clipped,fallback);check(preview.shouldProbeBlock(clipped),"DISCARD fallback lost wall probe");
  System.out.println("PASS: preview beam/movement anchors; hit/expiry endpoints; hook/fallback probing; CONTINUE removes both projections");
 }
}
'''.replace('METHODS', methods)
    with tempfile.TemporaryDirectory(prefix='gd-preview-laser-') as folder:
        path = Path(folder) / 'CheckPreviewLaser.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', folder, str(path)], check=True)
        subprocess.run(['java', '-cp', folder, 'CheckPreviewLaser'], check=True)


if __name__ == '__main__':
    main()
