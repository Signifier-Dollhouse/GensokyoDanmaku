"""Exercise YH target resolution/session entry port against small world adapters.

Does not start NeoForge, run real raycasts, resource payment or client HUD sync.
"""
from pathlib import Path
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/vibe/liteming/gensokyodanmaku"


def main():
    source = (ROOT / "content/capability/GrazeHelper.java").read_text(encoding="utf-8")
    functions = "\n".join(method(source, signature) for signature in (
        "public static LivingEntity getTarget(", "public static LivingEntity resolveSpellTarget(",
        "public static boolean isValidPlayerSpellTarget(", "public static void addSession(",
        "public static void enterPvpSpellDuel(", "public static PlayerDanmakuPolicy.TargetDisposition classifyPlayerSpellTarget(",
        "public static boolean isUntargetedPlayerSpellTarget(",
        "public static boolean canReceiveDanmaku("))
    functions = functions.replace("@Nullable ", "").replace("dev.xkmc.l2library.content.raytrace.", "")
    functions = functions.replace("vibe.liteming.gensokyodanmaku.init.registrate.YHEffects", "YHEffects")
    for name in ("SpellItem", "DynamicSpellItem"):
        source = (ROOT / f"content/item/danmaku/{name}.java").read_text(encoding="utf-8")
        assert "GrazeHelper.resolveSpellTarget(player)" in source
    source = (ROOT / "content/item/danmaku/DynamicSpellItem.java").read_text(encoding="utf-8")
    assert "addPlayerOpponent(opponent)" not in source
    policy = (ROOT / "content/capability/PlayerDanmakuPolicy.java").read_text(encoding="utf-8")
    policy = policy[policy.index("public final class"):].replace("public final class", "final class", 1)
    java = r"""
import java.util.*;
class Level {boolean client;final List<Player> players=new ArrayList<>();List<Player> players(){return players;}boolean isClientSide(){return client;}}
class Entity {}
class BaseProjectile extends Entity {Entity owner;Entity getOwner(){return owner;}public boolean canHitEntity(Entity target){return true;}}
class LivingEntity extends Entity {final UUID id=UUID.randomUUID();final Level world;boolean alive=true,beaten;Object team;
 LivingEntity(Level world){this.world=world;}boolean isAlive(){return alive;}Level level(){return world;}
 UUID getUUID(){return id;}boolean isAlliedTo(LivingEntity other){return team!=null&&team==other.team;}
 boolean hasEffect(Object effect){return beaten;}}
class Player extends LivingEntity {boolean card=true,creative,spectator;Player(Level world){super(world);world.players.add(this);}Object getTeam(){return team;}
 boolean isCreative(){return creative;}boolean isSpectator(){return spectator;}}
class YHEffects {static final Effect BEATEN=new Effect();static class Effect{Object holder(){return this;}}}
class Mob extends LivingEntity {LivingEntity target;Mob(Level world){super(world);}LivingEntity getTarget(){return target;}}
interface NeutralMob {}interface Enemy {}interface IYoukaiEntity {default boolean isTarget(Player p){return false;}}interface SpellRuntimeHost {}interface DanmakuHostProxy {}
class Zombie extends Mob implements Enemy {Zombie(Level world){super(world);}}
class Neutral extends Mob implements NeutralMob {Neutral(Level world){super(world);}}
class Host extends Mob implements IYoukaiEntity {Host(Level world){super(world);}}
class RuntimeHost extends Mob implements SpellRuntimeHost {RuntimeHost(Level world){super(world);}}
class Proxy extends RuntimeHost implements DanmakuHostProxy {Proxy(Level world){super(world);}}
class ShooterEntity extends RuntimeHost {LivingEntity owner;ShooterEntity(Level world){super(world);}LivingEntity getOwner(){return owner;}}
class RayTraceUtil {static LivingEntity selected;static LivingEntity serverGetTarget(Player p){return selected;}}
class GrazeCapability {
 static final GrazeCapability HOLDER=new GrazeCapability();static final Map<Player,GrazeCapability> caps=new IdentityHashMap<>();
 final Set<UUID> sessions=new HashSet<>(),opponents=new HashSet<>();LivingEntity current;boolean forced;int starts,syncs;
 GrazeCapability get(Player p){return caps.computeIfAbsent(p,x->new GrazeCapability());}
 Optional<LivingEntity> findAny(Player p){return Optional.ofNullable(current);}
 boolean isInDanmakuCombat(){return forced||!sessions.isEmpty()||!opponents.isEmpty();}
 boolean isInSession(UUID id){return sessions.contains(id);}void initSession(LivingEntity e){sessions.add(e.id);current=e;starts++;}
 boolean isForcedDanmakuCombat(){return forced;}void setForcedDanmakuCombat(boolean enabled,boolean unused){forced=enabled;}
 boolean canPlayerDanmakuHit(LivingEntity e){return true;}void addPlayerOpponent(Player p){opponents.add(p.id);}void sync(){syncs++;}
}
POLICY
class GrazeHelper {
 static boolean manual;
 static boolean isManualCombatMode(){return manual;}static boolean hasSpellCard(Player p){return p.card;}
 FUNCTIONS
}
public class CheckSpellTargetResolution {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static GrazeCapability cap(Player p){return GrazeCapability.HOLDER.get(p);}
 static void reset(){GrazeCapability.caps.clear();RayTraceUtil.selected=null;GrazeHelper.manual=false;}
 public static void main(String[] args){
  var world=new Level();var p=new Player(world);var neutral=new Neutral(world);var zombie=new Zombie(world);var host=new Host(world);
  RayTraceUtil.selected=neutral;check(GrazeHelper.resolveSpellTarget(p)==null,"passive ray target accepted");
  neutral.target=p;check(GrazeHelper.resolveSpellTarget(p)==neutral,"aggro neutral rejected");neutral.target=null;
  RayTraceUtil.selected=zombie;check(GrazeHelper.resolveSpellTarget(p)==zombie,"hostile ray target rejected");
  check(cap(p).starts==0,"ordinary enemy raycast fabricated STG host session");
  cap(p).current=host;RayTraceUtil.selected=neutral;
  check(GrazeHelper.resolveSpellTarget(p)==host,"invalid ray target lost current duel fallback");
  host.alive=false;check(GrazeHelper.resolveSpellTarget(p)==null,"dead fallback accepted");host.alive=true;
  RayTraceUtil.selected=host;check(GrazeHelper.resolveSpellTarget(p)==host&&cap(p).starts==1,"youkai selection did not establish session");
  GrazeHelper.resolveSpellTarget(p);check(cap(p).starts==1,"repeated selection restarted session");
  var runtime=new RuntimeHost(world);RayTraceUtil.selected=runtime;
  check(GrazeHelper.resolveSpellTarget(p)==runtime&&cap(p).sessions.contains(runtime.id),"GD runtime host not adapted");
  var shooter=new ShooterEntity(world);shooter.owner=p;check(!GrazeHelper.isValidPlayerSpellTarget(p,shooter),"own shooter accepted");
  shooter.owner=host;check(GrazeHelper.isValidPlayerSpellTarget(p,shooter),"enemy shooter rejected");
  p.team=new Object();host.team=p.team;check(!GrazeHelper.isValidPlayerSpellTarget(p,host),"allied target accepted");host.team=null;
  check(!GrazeHelper.isValidPlayerSpellTarget(p,new Proxy(world)),"invisible proxy selected instead of host");
  check(!GrazeHelper.isValidPlayerSpellTarget(p,new Zombie(new Level())),"cross-world target accepted");
  check(!GrazeHelper.isValidPlayerSpellTarget(p,p),"self target accepted");
  reset();
  check(!GrazeHelper.isUntargetedPlayerSpellTarget(p,neutral),"passive mob classified hostile");
  check(GrazeHelper.isUntargetedPlayerSpellTarget(p,zombie),"vanilla enemy classified neutral");
  check(!GrazeHelper.isUntargetedPlayerSpellTarget(p,host),"unengaged API youkai classified hostile");
  cap(p).sessions.add(host.id);check(GrazeHelper.isUntargetedPlayerSpellTarget(p,host),"active host opponent rejected");
  neutral.target=p;check(GrazeHelper.isUntargetedPlayerSpellTarget(p,neutral),"aggro neutral not hostile");neutral.target=null;
  var bystander=new Player(world);check(!GrazeHelper.isUntargetedPlayerSpellTarget(p,bystander),"unteamed bystander classified hostile");
  bystander.team=new Object();check(GrazeHelper.isUntargetedPlayerSpellTarget(p,bystander),"other team not hostile");
  reset();GrazeHelper.manual=true;RayTraceUtil.selected=host;GrazeHelper.resolveSpellTarget(p);
  check(cap(p).starts==0,"manual mode entered host session without player opting in");
  cap(p).forced=true;GrazeHelper.resolveSpellTarget(p);check(cap(p).starts==1,"manual active combat did not register host");
  reset();var opponent=new Player(world);RayTraceUtil.selected=opponent;
  check(GrazeHelper.resolveSpellTarget(p)==opponent,"explicit player rejected");
  check(cap(p).opponents.contains(opponent.id)&&cap(opponent).opponents.contains(p.id),"automatic duel not reciprocal before emission");
  check(cap(p).syncs==1&&cap(opponent).syncs==1,"duel state not synchronized");
  reset();GrazeHelper.manual=true;RayTraceUtil.selected=opponent;GrazeHelper.resolveSpellTarget(p);
  check(cap(p).forced&&cap(opponent).forced&&cap(p).opponents.contains(opponent.id),"armed manual duel not initialized");
  reset();GrazeHelper.manual=true;opponent.card=false;RayTraceUtil.selected=opponent;GrazeHelper.resolveSpellTarget(p);
  check(cap(p).forced&&!cap(opponent).forced&&cap(opponent).opponents.isEmpty(),"manual duel forced unarmed opponent into combat");
  reset();GrazeHelper.manual=true;p.card=false;RayTraceUtil.selected=opponent;GrazeHelper.resolveSpellTarget(p);
  check(!cap(p).forced&&cap(p).opponents.isEmpty(),"unarmed manual attacker entered combat");p.card=true;
  for(boolean manual:List.of(false,true))for(boolean attackerImmune:List.of(false,true))for(int state=0;state<4;state++){
   reset();GrazeHelper.manual=manual;var immune=attackerImmune?p:opponent;
   immune.creative=state==0;immune.spectator=state==1;immune.beaten=state==2;immune.alive=state!=3;
   RayTraceUtil.selected=opponent;GrazeHelper.resolveSpellTarget(p);
   check(!cap(p).isInDanmakuCombat()&&!cap(opponent).isInDanmakuCombat(),"immune participant entered PvP from card targeting");
   GrazeHelper.enterPvpSpellDuel(p,opponent);
   check(!cap(p).forced&&!cap(opponent).forced&&cap(p).syncs==0&&cap(opponent).syncs==0,"rejected PvP mutated forced state or synchronized combat");
   immune.creative=immune.spectator=immune.beaten=false;immune.alive=true;
  }
  reset();world.client=true;RayTraceUtil.selected=opponent;GrazeHelper.resolveSpellTarget(p);
  check(cap(p).opponents.isEmpty()&&cap(opponent).opponents.isEmpty(),"client mutated authoritative sessions");world.client=false;
  System.out.println("PASS: ray target categories, opponent fallback, shooter/ally/proxy/world guards, GD host sessions, manual/automatic reciprocal PvP, sync, client immunity");
 }
}
""".replace("FUNCTIONS", functions).replace("POLICY", policy)
    with tempfile.TemporaryDirectory(prefix="gd-target-resolution-") as folder:
        source = Path(folder) / "CheckSpellTargetResolution.java"
        source.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", folder, str(source)], check=True)
        subprocess.run(["java", "-cp", folder, "CheckSpellTargetResolution"], check=True)


if __name__ == "__main__":
    main()
