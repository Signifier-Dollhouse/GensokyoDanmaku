"""Run emission snapshots and client projection against small state adapters.

No game launch, spawn codec round-trip, GPU rendering or packet delivery is tested.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/vibe/liteming/gensokyodanmaku"


def main():
    classes = []
    for name in ("RuntimeDanmakuBulletEntity", "RuntimeDanmakuLaserEntity"):
        source = (ROOT / f"content/entity/danmaku/{name}.java").read_text(encoding="utf-8")
        assert "@SerialField private boolean playerSpellDamageRestricted;" in source
        assert "@SerialField private List<UUID> playerSpellTargets" in source
        assert "!isHarmfulToPlayer(living.getUUID())" in source
        methods = "\n".join(method(source, signature) for signature in (
            "public void restrictPlayerSpellDamage(", "public boolean isPlayerSpellProjectile()",
            "public boolean isHarmfulToPlayer("))
        methods = methods.replace("@Nullable ", "").replace(
            "vibe.liteming.gensokyodanmaku.content.capability.", "")
        classes.append(f"class {name} extends SimplifiedProjectile {{"
                       "UUID playerSpellTargetId;boolean playerSpellDamageRestricted;List<UUID> playerSpellTargets=new ArrayList<>();"
                       + methods + "}")
    source = (ROOT / "content/client/DanmakuClientState.java").read_text(encoding="utf-8")
    projection = method(source, "public static boolean isFriendlyToLocalPlayer(")
    for name in ("ItemBulletRenderer", "ItemLaserRenderer", "TextDanmakuRenderer"):
        source = (ROOT / f"client/render/danmaku/{name}.java").read_text(encoding="utf-8")
        assert "DanmakuClientState.isFriendlyToLocalPlayer(e)" in source
        assert ".isClientFriendly()" not in source
    java = r"""
import java.util.*;
class LivingEntity {final UUID id=UUID.randomUUID();final Level world;
 LivingEntity(Level world){this.world=world;}UUID getUUID(){return id;}Level level(){return world;}}
class Player extends LivingEntity {Player(Level world){super(world);world.players.add(this);}}
class Level {final List<Player> players=new ArrayList<>();List<Player> players(){return players;}}
class GrazeCapability {static final GrazeCapability HOLDER=new GrazeCapability();final Set<UUID> allowed=new HashSet<>();
 GrazeCapability get(Player p){return this;}boolean canPlayerDanmakuHit(Player p){return allowed.contains(p.id);}}
interface IDanmakuEntity {boolean isClientFriendly();}
class SimplifiedProjectile implements IDanmakuEntity {Player owner;boolean packetFriendly;
 Player getOwner(){return owner;}public boolean isClientFriendly(){return packetFriendly;}}
class Minecraft {static final Minecraft INSTANCE=new Minecraft();Player player;static Minecraft getInstance(){return INSTANCE;}}
PROJECTILES
class TextDanmakuEntity extends RuntimeDanmakuLaserEntity {}
class DanmakuClientState { PROJECTION }
public class CheckPlayerSpellVisibility {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static void testBullet(Level world,Player caster,Player selected,Player spectator){
  var p=new RuntimeDanmakuBulletEntity();p.owner=caster;
  check(p.isHarmfulToPlayer(spectator.id),"unrestricted bullet incorrectly has snapshot");
  p.restrictPlayerSpellDamage(selected);
  check(p.isHarmfulToPlayer(selected.id)&&!p.isHarmfulToPlayer(spectator.id),"bullet emission targets lost");
  GrazeCapability.HOLDER.allowed.clear();GrazeCapability.HOLDER.allowed.add(spectator.id);
  p.packetFriendly=false;Minecraft.INSTANCE.player=spectator;
  check(DanmakuClientState.isFriendlyToLocalPlayer(p),"spectator treated as hostile by stale host flag");
  p.packetFriendly=true;Minecraft.INSTANCE.player=selected;
  check(!DanmakuClientState.isFriendlyToLocalPlayer(p),"snapshot target hidden by stale friendly flag");
  check(p.isHarmfulToPlayer(selected.id)&&!p.isHarmfulToPlayer(spectator.id),"owner changes mutated old bullet snapshot");
  p.restrictPlayerSpellDamage(null);
  check(!p.isHarmfulToPlayer(selected.id)&&p.isHarmfulToPlayer(spectator.id),"snapshot reinitialization kept old targets");
 }
 public static void main(String[] args){
  var world=new Level();var caster=new Player(world);var selected=new Player(world);var spectator=new Player(world);
  GrazeCapability.HOLDER.allowed.add(selected.id);testBullet(world,caster,selected,spectator);
  for(var p:List.of(new RuntimeDanmakuLaserEntity(),new TextDanmakuEntity())){
   GrazeCapability.HOLDER.allowed.clear();GrazeCapability.HOLDER.allowed.add(selected.id);
   p.owner=caster;p.restrictPlayerSpellDamage(selected);p.packetFriendly=false;Minecraft.INSTANCE.player=spectator;
   check(DanmakuClientState.isFriendlyToLocalPlayer(p),"laser/text spectator visibility ignores snapshot");
   p.packetFriendly=true;Minecraft.INSTANCE.player=selected;
   check(!DanmakuClientState.isFriendlyToLocalPlayer(p),"laser/text target uses host flag instead of snapshot");
  }
  var ordinary=new RuntimeDanmakuBulletEntity();Minecraft.INSTANCE.player=spectator;
  ordinary.packetFriendly=false;check(!DanmakuClientState.isFriendlyToLocalPlayer(ordinary),"ordinary bullet forced friendly");
  ordinary.packetFriendly=true;check(DanmakuClientState.isFriendlyToLocalPlayer(ordinary),"ordinary API friendliness lost");
  Minecraft.INSTANCE.player=null;check(DanmakuClientState.isFriendlyToLocalPlayer(ordinary),"no local player broke fallback");
  System.out.println("PASS: bullet/laser/text snapshots, per-viewer visibility, stale host flags, retarget/reinitialize, ordinary/no-player fallback");
 }
}
""".replace("PROJECTILES", "\n".join(classes)).replace("PROJECTION", projection)
    with tempfile.TemporaryDirectory(prefix="gd-spell-visibility-") as folder:
        source = Path(folder) / "CheckPlayerSpellVisibility.java"
        source.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(source)], check=True)
        subprocess.run(["java", "-cp", folder, "CheckPlayerSpellVisibility"], check=True)


if __name__ == "__main__":
    main()
