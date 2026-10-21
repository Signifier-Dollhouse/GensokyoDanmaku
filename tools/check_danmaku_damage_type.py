"""Exercise dependency source(), GD damage event and damage policy with adapters.

This does not start NeoForge or validate Minecraft damage-type registry tags.
"""
from pathlib import Path
import subprocess
import tempfile
import zipfile
import sys

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

REPO = Path(__file__).resolve().parents[1]
ROOT = REPO / "src/main/java/vibe/liteming/gensokyodanmaku"


def main():
    with zipfile.ZipFile(REPO / "libs/danmaku_api-3.0.5+7-sources.jar") as archive:
        api = archive.read("dev/xkmc/danmakuapi/api/IDanmakuEntity.java").decode()
    resolver = method(api, "default DamageSource source()")
    resolver = resolver.replace("default DamageSource source()", "public DamageSource source()")
    events = (ROOT / "events/GeneralEventHandlers.java").read_text(encoding="utf-8")
    handler = method(events, "public static void resolveDanmakuDamageType(DanmakuDamageEvent event)")
    handler = handler.replace("net.minecraft.world.entity.Entity", "Entity")
    policy = (ROOT / "content/entity/danmaku/DanmakuDamagePolicy.java").read_text(encoding="utf-8")
    damage = method(policy, "public static void hurt(IDanmakuEntity danmaku, LivingEntity target)")
    java = r"""
import java.util.*;
class DamageSource { final String kind; Object direct;
 DamageSource(String kind){this.kind=kind;} Object getDirectEntity(){return direct;}}
class Entity {}
class LivingEntity extends Entity {int hurtTime,hits;DamageSource last;float damage;
 DamageSource getLastDamageSource(){return last;}
 boolean hurt(DamageSource source,float value){hits++;last=source;damage=value;return true;}}
class Player extends LivingEntity {}
interface IYoukaiEntity {void danmakuHitTarget(IDanmakuEntity d,DamageSource source,LivingEntity target);}
interface IDanmakuEntity {DamageSource source();BaseProjectile self();float damage(LivingEntity target);}
interface CardHolder {DamageSource getDanmakuDamageSource(IDanmakuEntity projectile);}
class DanmakuDamageTypes {static DamageSource danmaku(IDanmakuEntity projectile){var s=new DamageSource("danmaku");s.direct=projectile;return s;}}
class DanmakuDamageEvent {DamageSource source;final IDanmakuEntity projectile;
 DanmakuDamageEvent(LivingEntity owner,DamageSource source,IDanmakuEntity projectile){this.source=source;this.projectile=projectile;}
 IDanmakuEntity getBullet(){return projectile;}DamageSource getSource(){return source;}void setSource(DamageSource s){source=s;}}
class GeneralEventHandlers { HANDLER }
class NeoForge {static final NeoForge EVENT_BUS=new NeoForge();void post(DanmakuDamageEvent e){GeneralEventHandlers.resolveDanmakuDamageType(e);}}
class Holder extends LivingEntity implements CardHolder {final DamageSource fallback=new DamageSource("holder-default");
 public DamageSource getDanmakuDamageSource(IDanmakuEntity p){return fallback;}}
class BaseProjectile extends Entity implements IDanmakuEntity {
 LivingEntity owner=new Holder();
 RESOLVERpublic BaseProjectile self(){return this;}
 public float damage(LivingEntity target){return 7;} LivingEntity getOwner(){return owner;}}
class DamageType {DamageSource resolve(IDanmakuEntity projectile){
 var source=new DamageSource("abyssal");source.direct=projectile;return source;}}
class DanmakuEntityHelper {static Map<Object,ProjectileData> data=new IdentityHashMap<>();
 static ProjectileData get(Object entity){return data.get(entity);}
 static class ProjectileData {DamageType damageTypeOverride;}}
class ConfigValue {boolean value;boolean get(){return value;}}
class YHModConfig {static final YHModConfig COMMON=new YHModConfig();ConfigValue invulFrameForDanmaku=new ConfigValue();}
class RuntimeDanmakuBulletEntity extends BaseProjectile {}
class RuntimeDanmakuLaserEntity extends BaseProjectile {}
class TextDanmakuEntity extends RuntimeDanmakuLaserEntity {}
class DanmakuDamagePolicy { POLICY }
class Youkai extends LivingEntity implements IYoukaiEntity {
 DamageSource received;public void danmakuHitTarget(IDanmakuEntity d,DamageSource s,LivingEntity target){received=s;}}
public class CheckDanmakuDamageType {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 public static void main(String[] args){
  for(var projectile:List.of(new RuntimeDanmakuBulletEntity(),new RuntimeDanmakuLaserEntity(),new TextDanmakuEntity())){
   check(projectile.source()==((Holder)projectile.owner).fallback,"missing metadata must retain holder/default source");
   var data=new DanmakuEntityHelper.ProjectileData();DanmakuEntityHelper.data.put(projectile,data);
   check(projectile.source()==((Holder)projectile.owner).fallback,"missing override must retain holder/default source");
   data.damageTypeOverride=new DamageType();var target=new LivingEntity();
   DanmakuDamagePolicy.hurt(projectile,target);
   check(target.hits==1&&target.damage==7&&target.last.kind.equals("abyssal"),"override lost in vanilla damage dispatch");
   check(target.last.getDirectEntity()==projectile,"damage source lost direct projectile");
   var owner=new Youkai();projectile.owner=owner;DanmakuDamagePolicy.hurt(projectile,target);
   check(owner.received!=null&&owner.received.kind.equals("abyssal"),"youkai damage callback lost override");
   projectile.owner=new Holder();YHModConfig.COMMON.invulFrameForDanmaku.value=true;target.hurtTime=5;
   DanmakuDamagePolicy.hurt(projectile,target);check(target.hits==1,"override bypassed configured danmaku cooldown");
   YHModConfig.COMMON.invulFrameForDanmaku.value=false;
   data.damageTypeOverride=null;check(projectile.source()==((Holder)projectile.owner).fallback,"cleared override stuck");
  }
  System.out.println("PASS: API source -> GD override event -> vanilla/youkai dispatch, holder fallback, direct entity and cooldown");
 }
}
""".replace("RESOLVER", resolver).replace("HANDLER", handler).replace("POLICY", damage)
    with tempfile.TemporaryDirectory(prefix="gd-damage-type-") as folder:
        source = Path(folder) / "CheckDanmakuDamageType.java"
        source.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(source)], check=True)
        subprocess.run(["java", "-cp", folder, "CheckDanmakuDamageType"], check=True)


if __name__ == "__main__":
    main()
