"""Execute affected production certification paths with narrow Java adapters.

No NeoForge startup, network transport or visual verification is performed.
"""
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method

REPO = Path(__file__).resolve().parents[1]
ROOT = REPO / "src/main/java/vibe/liteming/gensokyodanmaku"


def source(name):
    return (ROOT / name).read_text(encoding="utf-8")


def simple(text):
    # Replace qualified project type names with imports represented by adapters.
    return re.sub(r"(?:vibe\.liteming\.gensokyodanmaku|dev\.xkmc\.danmakuapi)(?:\.[a-z_]+)*\.([A-Z]\w*)", r"\1", text)


def main():
    cap = source("content/capability/GrazeCapability.java")
    hit = method(cap, "public HitType performDanmakuHit(@Nullable LivingEntity source, float damage,")
    # The changed prefix ends before the unchanged ordinary LIFE loss path.
    hit = hit[:hit.index("int maxLoss =")] + "return HitType.LIFE; }"
    controller = source("content/spell/certification/CertificationController.java")
    transitions = "\n".join(method(controller, sig) for sig in [
        "public void onProjectileContact(ServerPlayer target)",
        "public void onPlayerBomb()", "public void onPlayerCastsOtherSpell()",
        "private void fail(SpellCertificationEntity e, CertificationFailReason reason)",
        "public boolean occupiesCombat()", "private void defeatPlayer()", "private boolean isTerminal()", "public void abort()",
    ])
    gateway = method(source("content/spell/certification/CertificationContactGateway.java"),
                     "public static boolean tryHandleContact(ServerPlayer target,")
    bomb = method(source("compat/stg/YHStgApi.java"), "public static boolean tryManualBomb(ServerPlayer player)")
    receive = method(source("content/capability/GrazeHelper.java"), "public static boolean canReceiveDanmaku(Player player)")
    forbid = method(source("content/capability/GrazeHelper.java"), "public static boolean forbidSpellCardWithMessage(Player player)")
    entity = source("content/spell/certification/SpellCertificationEntity.java")
    movement = method(entity, "protected void projectileMove()")
    tick = method(entity, "public void aiStep()")
    counter = source("content/spell/analysis/SpecialNodeCounter.java")
    shapes = method(counter, "private static boolean isExperimentalBullet(BulletProvider provider)") + "\n" + method(counter, "private static boolean isExperimentalShape(")
    with zipfile.ZipFile(REPO / "libs/danmaku_api-3.0.5+7-sources.jar") as archive:
        items = archive.read("dev/xkmc/danmakuapi/init/registrate/DanmakuItems.java").decode()
    enum_body = items.split("public enum Bullet implements DanmakuBullet {", 1)[1].split(";", 1)[0]
    names = re.findall(r"^\s*([A-Z_]+)\(", enum_body, re.M)
    assert {"CARD", "DAGGER", "BUTTERFLY"} <= set(names)
    java = r'''
import java.util.*;
@interface Nullable {}
class LivingEntity {}
class Player extends LivingEntity {
 boolean creative,spectator,beaten;
 boolean isCreative(){return creative;} boolean isSpectator(){return spectator;}
 boolean isAlive(){return true;} boolean hasEffect(Object effect){return beaten;}
}
class YHEffects {static final Effect BEATEN=new Effect();static class Effect {Object holder(){return this;}}}
class ServerPlayer extends Player {
 final UUID id=UUID.randomUUID(); int messages;
 UUID getUUID(){return id;} void displayClientMessage(Object text,boolean bar){messages++;}
}
enum CertificationState {ACTIVE,PREPARE,SUCCESS,FAILED,ABORTED,SYSTEM_ERROR}
enum CertificationFailReason {HIT,BOMB,OTHER_SPELL,ABORTED,SYSTEM_ERROR,RUNTIME_LIMIT;
 String id(){return name().toLowerCase();} Object displayName(){return this;}}
class CertificationManager {
 static final CertificationManager INSTANCE=new CertificationManager();
 final Map<ServerPlayer,CertificationController> trials=new HashMap<>();
 CertificationController getActiveTrial(ServerPlayer p){return trials.get(p);}
}
class CertificationContactGateway {GATEWAY}
class CertificationController {
 CertificationState state=CertificationState.ACTIVE; CertificationFailReason failReason;
 final SpellCertificationEntity entity; final ServerPlayer author; final UUID authorId;
 boolean combatOwnedByCertification=true; int refunds,restores,events,syncs,drafts;
 CertificationController(ServerPlayer p){author=p;authorId=p.id;entity=new SpellCertificationEntity();entity.targets.add(p.id);entity.trial=this;}
 boolean isActive(){return state==CertificationState.ACTIVE;}
 void restoreCombatState(){restores++;} void logState(String message){}
 void refund(){refunds++;} void removeDisplayItem(){} void returnDraft(SpellCertificationEntity e){drafts++;}
 void postCertificationEvent(){events++;} void syncState(){syncs++;}
 TRANSITIONS
}
class YHLangData {static final Text CERT_FAIL=new Text();static class Text{Object get(Object reason){return reason;}}}
class YHModConfig {static final Config COMMON=new Config();static class Config {
 final Value spellHealthInvulTime=new Value(),missInvulTime=new Value();} static class Value {int get(){return 20;}}}
class StgBombEvent {record Auto(ServerPlayer p,LivingEntity source,int erased){} record Manual(ServerPlayer p,int erased){}}
class NeoForge {static final Bus EVENT_BUS=new Bus();static class Bus{void post(Object event){}}}
class YHStgApi {
 static GrazeCapability current;static int defeats;
 static GrazeCapability cap(ServerPlayer p){current.player=p;return current;}
 static void defeat(ServerPlayer p){defeats++;p.beaten=true;
  // Side effects can re-enter certification, but must not overwrite HIT/refund twice.
  CertificationManager.INSTANCE.getActiveTrial(p).onPlayerBomb();
 }
 BOMB
}
class GrazeHelper {
 RECEIVE
 static boolean autoSuccess=true;static int casts;
 static boolean tryCastBombSpell(ServerPlayer p){casts++;return autoSuccess;}
 static boolean forbidDanmaku(Player p){return p instanceof ServerPlayer sp && sp.beaten;}
 FORBID
}
class SpellContainer {static int barHits;static boolean hasActiveSpellBar(Player p){return true;}
 static GrazeCapability.HitType consumeSpellBarHit(ServerPlayer p,LivingEntity source,float damage,boolean own){barHits++;return null;}}
class GrazeCapability {
 enum HitType {NONE,INVUL,BOMB,LIFE,LAST}
 Player player; int invul=99,erasures;boolean spellInvulnerable=true,dirty;
 boolean hasInitializedCombatContext(LivingEntity source){return true;}
 int eraseActiveDanmakuForHit(LivingEntity source){erasures++;return 0;}
 int eraseActiveDanmaku(int radius,boolean sessions){return 0;} void sync(){}
 boolean isInDanmakuCombat(){return true;}
 Mode getStgCombatMode(){return new Mode();}static class Mode{boolean autoBombOnHit(){return true;}}
 HIT
}
class World {boolean client;boolean isClientSide(){return client;}}
class EntityBase extends LivingEntity {
 final World world=new World();double x,y,z,lerpX,lerpY,lerpZ,lerpYRot,lerpXRot,lerpYHeadRot;int lerpSteps,lerpHeadSteps;
 World level(){return world;} void aiStep(){}
 void lerpPositionAndRotationStep(int steps,double a,double b,double c,double yaw,double pitch){x+=(a-x)/steps;y+=(b-y)/steps;z+=(c-z)/steps;}
 void lerpHeadRotationStep(int steps,double yaw){}
}
class SpellCertificationEntity extends EntityBase {
 CertificationController trial;CertificationController controller(){return trial;}
 final Set<UUID> targets=new HashSet<>(); MovementController controller;Runtime spellRuntime;
 final Holder danmakuHolder=new Holder();int erases,queues;
 void eraseAllDanmaku(Object target){erases++;}SpellCertificationEntity getDanmakuHolder(){return this;}void clearSentQueue(){queues++;}
 void tickDefeatPresentation(){}Object targetEntity(){return null;}
 void applySpellMovement(){x+=5;}
 MOVE
 TICK
}
class MovementController {double displayX=-1;boolean isActive(){return true;}void tick(SpellCertificationEntity e){}
 void syncDisplayItem(SpellCertificationEntity e){displayX=e.x;}}
class Runtime {boolean isFinished(){return false;}void tick(SpellCertificationEntity e){}}
class Holder {boolean isEmpty(){return true;}void tickDanmaku(SpellCertificationEntity e,Object target){}}
interface DanmakuBullet {}
class DanmakuItems {enum Bullet implements DanmakuBullet {BULLET_NAMES}}
class GDMBullets {enum Shape implements DanmakuBullet{MOON,GIANT_YINYANG,CUSTOM,YINYANG_2D}}
interface BulletProvider {
 record Constant(DanmakuBullet bullet)implements BulletProvider{}
 record Indexed(List<DanmakuBullet> palette)implements BulletProvider{}
 record RandomChoice(List<DanmakuBullet> palette)implements BulletProvider{}
}
class SpecialNodeCounter {
 SHAPES
 static boolean experimental(BulletProvider provider){return isExperimentalBullet(provider);}
}
public class CheckCertificationMigration {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static CertificationController trial(ServerPlayer p){var t=new CertificationController(p);CertificationManager.INSTANCE.trials.put(p,t);return t;}
 public static void main(String[] args){
  var p=new ServerPlayer();var t=trial(p);var cap=new GrazeCapability();cap.player=p;YHStgApi.current=cap;
  check(cap.performDanmakuHit(t.entity,4,false)==GrazeCapability.HitType.LAST,"contact not settled as defeat");
  check(t.failReason==CertificationFailReason.HIT && p.beaten && YHStgApi.defeats==1,"No-Hit contact did not apply HIT/beaten");
  check(GrazeHelper.casts==0 && SpellContainer.barHits==0 && cap.erasures==0,"i-frames/bar/auto-bomb ran before No-Hit");
  check(t.refunds==1 && t.events==1 && t.state==CertificationState.FAILED,"reentrant failure settled more than once");
  check(!CertificationContactGateway.tryHandleContact(p,t.entity),"terminal trial handled second hit");
  var stranger=new ServerPlayer();check(!CertificationContactGateway.tryHandleContact(stranger,t.entity),"trial leaked to observer");
  for(var state:List.of(CertificationState.PREPARE,CertificationState.ACTIVE)){
   var a=trial(new ServerPlayer());a.state=state;a.abort();a.abort();
   check(a.state==CertificationState.ABORTED && a.refunds==1 && a.drafts==1 && a.events==1,"abort settled twice");
  }
  var b=new ServerPlayer();var bt=trial(b);
  check(!YHStgApi.tryManualBomb(b) && bt.failReason==CertificationFailReason.BOMB && !b.beaten,"manual Bomb was confused with contact");
  check(GrazeHelper.casts==0,"failed certification also spent/cast Bomb");
  var s=new ServerPlayer();var st=trial(s);
  check(GrazeHelper.forbidSpellCardWithMessage(s) && st.failReason==CertificationFailReason.OTHER_SPELL,"other-card gate omitted");
  var normal=new ServerPlayer();cap.player=normal;cap.invul=0;cap.spellInvulnerable=false;
  check(cap.performDanmakuHit(new LivingEntity(),4,false)==GrazeCapability.HitType.BOMB && GrazeHelper.casts==1,"ordinary novice auto-bomb regressed");
  int beforeCasts=GrazeHelper.casts;
  normal.creative=true;
  check(cap.performDanmakuHit(new LivingEntity(),4,false)==GrazeCapability.HitType.NONE,"creative contact reached resource settlement");
  check(GrazeHelper.casts==beforeCasts && !normal.beaten,"creative contact cast Bomb or caused beaten");
  normal.creative=false;normal.spectator=true;
  check(!GrazeHelper.canReceiveDanmaku(normal),"spectator entered STG");
  normal.spectator=false;normal.beaten=true;
  check(!GrazeHelper.canReceiveDanmaku(normal),"beaten player entered STG");
  var client=new SpellCertificationEntity();client.world.client=true;client.lerpX=9;client.lerpY=6;client.lerpZ=-3;client.lerpSteps=3;client.lerpHeadSteps=2;
  client.projectileMove();check(client.x==3 && client.lerpSteps==2 && client.lerpHeadSteps==1,"network lerp targets not consumed");
  client.projectileMove();client.projectileMove();check(client.x==9 && client.y==6 && client.z==-3 && client.lerpSteps==0,"circle host never reached server position");
  client.projectileMove();check(client.x==9,"stationary client host drifted");
  var server=new SpellCertificationEntity();server.lerpSteps=3;server.lerpX=99;server.projectileMove();check(server.x==0 && server.lerpSteps==3,"client interpolation moved authoritative host");
  server.controller=new MovementController();server.spellRuntime=new Runtime();server.aiStep();
  check(server.x==5 && server.controller.displayX==5,"display card projected pre-movement position");
  for(var shape:DanmakuItems.Bullet.values()){
   if(shape==DanmakuItems.Bullet.BUTTERFLY)continue;
   check(!SpecialNodeCounter.experimental(new BulletProvider.Constant(shape)),"API shape incorrectly requires EXP: "+shape);
   check(!SpecialNodeCounter.experimental(new BulletProvider.Indexed(List.of(shape))),"indexed API shape requires EXP: "+shape);
   check(!SpecialNodeCounter.experimental(new BulletProvider.RandomChoice(List.of(shape))),"random API shape requires EXP: "+shape);
  }
  check(SpecialNodeCounter.experimental(new BulletProvider.Constant(GDMBullets.Shape.MOON)),"custom EXP gate lost");
  check(SpecialNodeCounter.experimental(new BulletProvider.Constant(DanmakuItems.Bullet.BUTTERFLY)),"existing butterfly policy changed");
  System.out.println("PASS: creative/spectator/beaten immunity; HIT/beaten before invul/bar/auto-bomb; terminal idempotence; BOMB/OTHER_SPELL separation; ordinary auto-bomb; client position targets; post-movement card projection; API bullet policy coverage");
 }
}
'''
    for key, value in dict(GATEWAY=gateway, TRANSITIONS=transitions, BOMB=bomb,
                           FORBID=forbid, RECEIVE=receive, HIT=hit, MOVE=movement, TICK=tick,
                           SHAPES=shapes, BULLET_NAMES=",".join(names)).items():
        if key in {"GATEWAY", "BULLET_NAMES"}:
            java = java.replace(key, simple(value))
        else:
            java = re.sub(r"(?m)^\s*" + key + r"\s*$", lambda match: simple(value), java)
    with tempfile.TemporaryDirectory(prefix="gd-certification-") as directory:
        path = Path(directory) / "CheckCertificationMigration.java"
        path.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", directory, str(path)], check=True)
        subprocess.run(["java", "-cp", directory, "CheckCertificationMigration"], check=True)


if __name__ == "__main__":
    main()
