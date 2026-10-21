"""Execute production hit cleanup with source/proxy adapters; no Minecraft world."""
from pathlib import Path
import subprocess
import tempfile
from check_player_clone_lifecycle import method


def main():
    root = Path(__file__).resolve().parents[1]
    source = (root / "src/main/java/vibe/liteming/gensokyodanmaku/content/capability/GrazeCapability.java").read_text("utf-8")
    # Routing checks complement the container's executable clear-domain checks.
    for signature, expected in (
        ("public HitType performDanmakuHit(@Nullable LivingEntity source, float damage,", "clearCombat"),
        ("public void setForcedDanmakuCombat(boolean enabled, boolean adminBypass)", "clearOutsideCombat"),
        ("public void setSpellPermissionOverride(int level)", "clearSpellCasts"),
        ("private void eraseDefeatDanmaku(", "clearCombat"),
        ("public void clearCombatState(boolean eraseDanmaku)", "clearCombat"),
    ):
        body = method(source, signature)
        assert "SpellContainer." + expected + "(" in body, signature
        assert "SpellContainer.clear(" not in body, signature
    hit = method(source, "private int eraseActiveDanmakuForHit(").replace("@Nullable ", "")
    java = """
import java.util.*;
class Box {int marker;Box(int n){marker=n;}Box inflate(int n){return this;}}
class LivingEntity {final Box box=new Box(99);Box getBoundingBox(){return box;}}
class Player extends LivingEntity {final ServerLevel world=new ServerLevel();ServerLevel level(){return world;}}
class ServerPlayer extends Player {int combatClears,fullClears;}
class ServerLevel {
 List<EntitySpellProxyEntity> proxies=new ArrayList<>();Box searched;
 List<EntitySpellProxyEntity> getEntitiesOfClass(Class<EntitySpellProxyEntity> cls,Box box){searched=box;return proxies;}
}
class EntitySpellProxyEntity {
 final LivingEntity owner,target;int shots;
 EntitySpellProxyEntity(LivingEntity o,LivingEntity t,int n){owner=o;target=t;shots=n;}
 LivingEntity owner(){return owner;}LivingEntity targetEntity(){return target;}
 int eraseAllDanmakuAndCount(Player p){int n=shots;shots=0;return n;}
}
class SpellContainer {
 static void clearCombat(ServerPlayer p){p.combatClears++;}
 static void clear(ServerPlayer p){p.fullClears++;}
}
public class CheckHitCleanup {
 Player player=new Player();int sessionErasures;
 int eraseActiveDanmaku(double radius,boolean sessionsOnly){sessionErasures++;return 2;}
 HIT
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 public static void main(String[] args){
  var test=new CheckHitCleanup();var caster=new LivingEntity();var other=new LivingEntity();
  var own=new EntitySpellProxyEntity(caster,test.player,7);
  var foreign=new EntitySpellProxyEntity(other,test.player,8);
  var otherTarget=new EntitySpellProxyEntity(caster,other,9);
  test.player.world.proxies.addAll(List.of(own,foreign,otherTarget));
  check(test.eraseActiveDanmakuForHit(caster)==9,"source proxy output not counted/cleared");
  check(own.shots==0&&foreign.shots==8&&otherTarget.shots==9,"wrong owner/target cleared");
  check(test.player.world.searched==caster.box,"search centered on player instead of distant caster");
  check(test.eraseActiveDanmakuForHit(caster)==2,"repeated cleanup counted erased output twice");
  var attacker=new ServerPlayer();test.eraseActiveDanmakuForHit(attacker);
  check(attacker.combatClears==1&&attacker.fullClears==0,"PvP erased ambient projectiles");
  check(test.eraseActiveDanmakuForHit(null)==2,"ownerless hit skipped session erasure");
  System.out.println("PASS: cleanup caller domains, distant source proxy, owner/target isolation and PvP erasure");
 }
}
""".replace("HIT", hit)
    with tempfile.TemporaryDirectory(prefix="gd-hit-cleanup-") as directory:
        path = Path(directory) / "CheckHitCleanup.java"
        path.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", directory, str(path)], check=True)
        subprocess.run(["java", "-cp", directory, "CheckHitCleanup"], check=True)


if __name__ == "__main__":
    main()
