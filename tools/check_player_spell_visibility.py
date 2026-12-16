"""Run emission snapshots and client projection against small state adapters.

Includes API physical/policy methods and GD redirect body with world adapters.
No game launch, Mixin transformation, spawn codec, GPU or packet delivery is tested.
"""
from pathlib import Path
import subprocess
import sys
import tempfile
import re
import zipfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/vibe/liteming/gensokyodanmaku"


def main():
    classes = []
    for name in ("RuntimeDanmakuBulletEntity", "RuntimeDanmakuLaserEntity"):
        source = (ROOT / f"content/entity/danmaku/{name}.java").read_text(encoding="utf-8")
        assert "@SerialField private boolean playerSpellDamageRestricted;" in source
        assert "@SerialField private List<UUID> playerSpellTargets" in source
        methods = "\n".join(method(source, signature) for signature in (
            "public void restrictPlayerSpellDamage(", "public boolean isPlayerSpellProjectile()",
            "public boolean isHarmfulToPlayer(", "public boolean hasHarmfulPlayerSnapshot()",
            "public void setHarmfulPlayerSnapshot(", "public @Nullable UUID playerSpellTargetId()",
            "public boolean canHitEntity("))
        methods = methods.replace("@Nullable ", "").replace(
            "vibe.liteming.gensokyodanmaku.content.capability.", "")
        classes.append(f"class {name} extends SimplifiedProjectile implements SpellProjectileTargets {{"
                       "UUID playerSpellTargetId;boolean playerSpellDamageRestricted,harmfulPlayerSnapshotPresent;Entity ignoredEmitter;boolean isHolding(){return false;}List<UUID> playerSpellTargets=new ArrayList<>();"
                       + methods + "}")
    source = (ROOT / "content/client/DanmakuClientState.java").read_text(encoding="utf-8")
    projection = method(source, "public static boolean isFriendlyToLocalPlayer(")
    for name in ("ItemBulletRenderer", "ItemLaserRenderer", "TextDanmakuRenderer"):
        source = (ROOT / f"client/render/danmaku/{name}.java").read_text(encoding="utf-8")
        assert "DanmakuClientState.isFriendlyToLocalPlayer(e)" in source
        assert ".isClientFriendly()" not in source
    java = r"""
import java.util.*;
@interface Nullable {}
class Entity {final UUID id=UUID.randomUUID();Level world;Object team;boolean hittable=true;
 Entity(Level world){this.world=world;}UUID getUUID(){return id;}Level level(){return world;}
 boolean isAlliedTo(Entity other){return team!=null&&team==other.team;}
 boolean canBeHitByProjectile(){return hittable;}boolean isPassenger(){return false;}
 boolean isPassengerOfSameVehicle(Entity e){return false;}}
class LivingEntity extends Entity {LivingEntity(Level world){super(world);}
 LivingEntity getLastHurtMob(){return null;}LivingEntity getLastHurtByMob(){return null;}}
class PartEntity<T extends Entity> extends Entity {final T parent;PartEntity(T parent){super(parent.level());this.parent=parent;}T getParent(){return parent;}}
class Mob extends LivingEntity {Mob(Level world){super(world);}LivingEntity getTarget(){return null;}}
class Player extends LivingEntity {boolean eligible=true;Player(Level world){super(world);world.players.add(this);}}
class Youkai extends LivingEntity implements IYoukaiEntity {final Set<UUID> targets=new HashSet<>();
 Youkai(Level world){super(world);}public boolean isTarget(Player p){return targets.contains(p.id);}}
interface IYoukaiEntity {boolean isTarget(Player p);}
class Level {final List<Player> players=new ArrayList<>();List<Player> players(){return players;}}
class CertificationContactGateway {
 static Entity isolated;
 static boolean blocksContact(Entity owner,Entity target){
  while(target instanceof PartEntity<?> part)target=part.getParent();
  return isolated!=null && (owner==isolated || target==isolated);
 }
}
class GrazeHelper {
 static boolean canReceiveDanmaku(Player p){return p.eligible;}
 static boolean isUntargetedPlayerSpellTarget(Player p,LivingEntity t){return t!=p&&!p.isAlliedTo(t)&&(t instanceof Player?t.team!=null:t instanceof Mob);}}
interface IDanmakuEntity {boolean isClientFriendly();static boolean canHurt(Entity owner,Entity target){return false;}}
class PhysicalProjectile extends Entity {LivingEntity owner;PhysicalProjectile(){super(null);}LivingEntity getOwner(){return owner;}
 PHYSICAL_FILTER }
class SimplifiedProjectile extends PhysicalProjectile implements IDanmakuEntity {boolean packetFriendly;
 public boolean isClientFriendly(){return packetFriendly;}
 API_FILTER
 REDIRECT
}
TARGET_POLICY
class Minecraft {static final Minecraft INSTANCE=new Minecraft();Player player;static Minecraft getInstance(){return INSTANCE;}}
PROJECTILES
class TextDanmakuEntity extends RuntimeDanmakuLaserEntity {}
class DanmakuClientState { PROJECTION }
public class CheckPlayerSpellVisibility {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static void testBullet(Level world,Player caster,Player selected,Player spectator){
  var p=new RuntimeDanmakuBulletEntity();p.owner=caster;
  check(p.isHarmfulToPlayer(spectator.id),"unrestricted bullet incorrectly has snapshot");
  p.restrictPlayerSpellDamage(selected);p.captureHarmfulPlayerSnapshot(caster,selected);
  check(p.isHarmfulToPlayer(selected.id)&&!p.isHarmfulToPlayer(spectator.id),"bullet emission targets lost");
  spectator.team=new Object();
  p.packetFriendly=false;Minecraft.INSTANCE.player=spectator;
  check(DanmakuClientState.isFriendlyToLocalPlayer(p),"spectator treated as hostile by stale host flag");
  p.packetFriendly=true;Minecraft.INSTANCE.player=selected;
  check(!DanmakuClientState.isFriendlyToLocalPlayer(p),"snapshot target hidden by stale friendly flag");
  check(p.isHarmfulToPlayer(selected.id)&&!p.isHarmfulToPlayer(spectator.id),"owner changes mutated old bullet snapshot");
  p.restrictPlayerSpellDamage(null);p.captureHarmfulPlayerSnapshot(caster,null);
  check(!p.isHarmfulToPlayer(selected.id)&&p.isHarmfulToPlayer(spectator.id),"snapshot reinitialization kept old targets");
 }
 public static void main(String[] args){
  var world=new Level();var caster=new Player(world);var selected=new Player(world);var spectator=new Player(world);
  testBullet(world,caster,selected,spectator);spectator.team=null;
  for(var p:List.of(new RuntimeDanmakuLaserEntity(),new TextDanmakuEntity())){
   p.owner=caster;p.restrictPlayerSpellDamage(selected);p.captureHarmfulPlayerSnapshot(caster,selected);p.packetFriendly=false;Minecraft.INSTANCE.player=spectator;
   check(DanmakuClientState.isFriendlyToLocalPlayer(p),"laser/text spectator visibility ignores snapshot");
   p.packetFriendly=true;Minecraft.INSTANCE.player=selected;
   check(!DanmakuClientState.isFriendlyToLocalPlayer(p),"laser/text target uses host flag instead of snapshot");
  }
  for(var p:List.of(new RuntimeDanmakuBulletEntity(),new RuntimeDanmakuLaserEntity(),new TextDanmakuEntity())) {
   p.owner=caster;var targets=(SpellProjectileTargets)p;
   if(p instanceof RuntimeDanmakuBulletEntity b)b.restrictPlayerSpellDamage(selected);
   else ((RuntimeDanmakuLaserEntity)p).restrictPlayerSpellDamage(selected);
   targets.captureHarmfulPlayerSnapshot(caster,selected);
   check(p.canHitEntity(selected),"API owner policy swallowed explicit snapshot target");
   check(p.canHitEntity(new PartEntity<>(selected)),"multipart player snapshot lost");
   CertificationContactGateway.isolated=selected;
   check(!p.canHitEntity(selected)&&!p.canHitEntity(new PartEntity<>(selected)),"old target snapshot bypassed trial");
   CertificationContactGateway.isolated=caster;
   check(!p.canHitEntity(selected),"bystander intercepted trial shots");
   CertificationContactGateway.isolated=null;
   check(p.canHitEntity(selected),"trial exit did not restore target policy");
   check(!p.canHitEntity(spectator),"unteamed bystander hit");
   check(!p.canHitEntity(new PartEntity<>(spectator)),"multipart bystander bypassed snapshot");
   selected.eligible=false;check(!p.canHitEntity(selected),"creative/spectator/beaten hit");selected.eligible=true;
   selected.hittable=false;check(!p.canHitEntity(selected),"physical filter bypassed");selected.hittable=true;
   caster.team=new Object();selected.team=caster.team;check(!p.canHitEntity(selected),"physical alliance bypassed");selected.team=null;caster.team=null;
   check(!p.canHitEntity(caster),"self hit");p.owner=null;check(!p.canHitEntity(selected),"ownerless hit");p.owner=caster;
   var mob=new Mob(world);var passive=new LivingEntity(world);
   check(p.canHitEntity(mob)&&!p.canHitEntity(passive),"collateral target classification lost");
   var enemy=new Youkai(world);enemy.targets.add(selected.id);p.owner=enemy;
   targets.captureHarmfulPlayerSnapshot(enemy,selected);
   enemy.targets.clear();enemy.targets.add(spectator.id);
   check(p.canHitEntity(selected)&&!p.canHitEntity(spectator),"enemy retarget mutated existing projectile snapshot");
   Minecraft.INSTANCE.player=selected;check(!DanmakuClientState.isFriendlyToLocalPlayer(p),"enemy target falsely faded");
   Minecraft.INSTANCE.player=spectator;check(DanmakuClientState.isFriendlyToLocalPlayer(p),"enemy bystander not faded");
  }
  for(var p:List.of(new RuntimeDanmakuBulletEntity(),new RuntimeDanmakuLaserEntity(),new TextDanmakuEntity())) {
   var enemy=new Youkai(world);enemy.targets.add(selected.id);p.owner=enemy;
   var targets=(SpellProjectileTargets)p;targets.captureHarmfulPlayerSnapshot(enemy,selected);
   check(!targets.isPlayerSpellProjectile()&&targets.hasHarmfulPlayerSnapshot(),"enemy spell lost snapshot identity");
   enemy.targets.clear();enemy.targets.add(spectator.id);
   check(p.canHitEntity(selected)&&!p.canHitEntity(spectator),"unrestricted enemy spell ignored frozen snapshot");
   Minecraft.INSTANCE.player=spectator;check(DanmakuClientState.isFriendlyToLocalPlayer(p),"unrestricted enemy snapshot not rendered");
   var mob=new Mob(world);p.owner=mob;targets.captureHarmfulPlayerSnapshot(mob,spectator);
   check(!p.canHitEntity(selected)&&p.canHitEntity(spectator),"command mob snapshot failed");
   var ally=new Object();caster.team=ally;selected.team=ally;p.owner=caster;
   targets.captureHarmfulPlayerSnapshot(caster,selected);
   check(!targets.isHarmfulToPlayer(selected.id),"allied explicit target included in snapshot");
   caster.team=null;selected.team=null;
  }
  var ordinary=new RuntimeDanmakuBulletEntity();Minecraft.INSTANCE.player=spectator;
  ordinary.packetFriendly=false;check(!DanmakuClientState.isFriendlyToLocalPlayer(ordinary),"ordinary bullet forced friendly");
  ordinary.packetFriendly=true;check(DanmakuClientState.isFriendlyToLocalPlayer(ordinary),"ordinary API friendliness lost");
  Minecraft.INSTANCE.player=null;check(DanmakuClientState.isFriendlyToLocalPlayer(ordinary),"no local player broke fallback");
  System.out.println("PASS: bullet/laser/text player/enemy snapshots, API collision redirect, physical guards, multipart, retarget and per-viewer projection");
 }
}
""".replace("PROJECTILES", "\n".join(classes)).replace("PROJECTION", projection)
    policy = (ROOT / "content/entity/danmaku/SpellProjectileTargets.java").read_text(encoding="utf-8")
    policy = re.sub(r"(?m)^(?:package|import) .+;\s*", "", policy).replace("public interface", "interface", 1)
    redirect = method((ROOT / "mixin/SpellProjectileTargetsMixin.java").read_text(encoding="utf-8"), "private boolean gd$useSpellTargets(")
    with zipfile.ZipFile(Path(__file__).resolve().parents[1] / "libs/danmaku_api-3.0.5+7-sources.jar") as archive:
        api = method(archive.read("dev/xkmc/danmakuapi/content/entity/DanmakuBulletEntity.java").decode(), "public boolean canHitEntity(")
        laser_api = method(archive.read("dev/xkmc/danmakuapi/content/entity/DanmakuLaserEntity.java").decode(), "public boolean canHitEntity(")
        assert api == laser_api, "Review both API collision adapters when superclass methods diverge"
    with zipfile.ZipFile(Path(__file__).resolve().parents[1] / "libs/fast_projectile_api-3.1.0-sources.jar") as archive:
        physical = method(archive.read("dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.java").decode(), "public boolean canHitEntity(")
    java = java.replace("TARGET_POLICY", policy).replace("API_FILTER", api.replace("IDanmakuEntity.canHurt", "gd$useSpellTargets")).replace("REDIRECT", redirect).replace("PHYSICAL_FILTER", physical)
    with tempfile.TemporaryDirectory(prefix="gd-spell-visibility-") as folder:
        source = Path(folder) / "CheckPlayerSpellVisibility.java"
        source.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(source)], check=True)
        subprocess.run(["java", "-cp", folder, "CheckPlayerSpellVisibility"], check=True)


if __name__ == "__main__":
    main()
