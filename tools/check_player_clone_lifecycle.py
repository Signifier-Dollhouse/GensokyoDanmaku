"""Execute production clone/access/cleanup methods with narrow Java adapters.

No Minecraft/NeoForge startup: this checks lifecycle ordering and state reset,
not actual respawn transport or entity spawn codecs.
"""
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/main/java/vibe/liteming/gensokyodanmaku"


def method(source, signature):
    start = source.index(signature)
    brace = source.index("{", start)
    depth = 1
    end = brace + 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end]


def main():
    cap = (SOURCE / "content/capability/GrazeCapability.java").read_text(encoding="utf-8")
    events = (SOURCE / "events/GeneralEventHandlers.java").read_text(encoding="utf-8")
    methods = "\n".join(method(cap, sig) for sig in [
        "public void init(Player player)", "public static GrazeCapability get(Player player)",
        "public void onClone(Player player, boolean isWasDeath)",
        "private void applyDefaultResources(boolean forceExact)",
        "private boolean clearTransientPoints()", "private void settleCombatIfIdle()",
        "public int eraseActiveDanmaku(double radius, boolean sessionsOnly)",
        "public void clearCombatState(boolean eraseDanmaku)",
    ])
    event_methods = "\n".join(method(events, sig) for sig in [
        "public static void onPlayerClone(PlayerEvent.Clone event)",
        "private static void clearPlayerSpells(LivingEntity entity)",
        "public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event)",
        "public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event)",
    ])
    event_methods = event_methods.replace('vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager', 'CertificationManager')
    java = r'''
import java.util.*;
class YHModConfig {
 static String provider="youkaishomecoming:experience";
 static final YHModConfig COMMON=new YHModConfig();
 final java.util.function.Supplier<String> certificationStartPaymentProvider=()->provider;
}
class SpellPaymentProviders {static final String POINTS="youkaishomecoming:points";}
class CertificationManager {
 static final CertificationManager INSTANCE=new CertificationManager();
 ServerPlayer owner;
 CertificationManager getActiveTrial(ServerPlayer p){return owner==p?this:null;}
 void onDisconnect(){owner.data.hidden+=5;owner=null;}
}
class LivingEntity {}
class Player extends LivingEntity {
 final GrazeCapability data = new GrazeCapability(); final ServerLevel world = new ServerLevel();
 final Vec3 pos = new Vec3(); int spellClears, controlResets;
 GrazeCapability getData(Object key){return data;} Vec3 position(){return pos;}
 Object level(){return world;}
}
class ServerPlayer extends Player {}
class Vec3 {}
class ServerLevel { Map<UUID,LivingEntity> entities = new HashMap<>(); LivingEntity getEntity(UUID id){return entities.get(id);} }
class GensokyoDanmaku {static final Key GRAZE=new Key(); static class Key {Object get(){return this;}}}
class PlayerCapabilityTemplate {public void onClone(Player p,boolean death){}}
class GrazeHelper {static int getInitialResource(Player p){Objects.requireNonNull(p);return 3;}
 static int getInitialPower(Player p){Objects.requireNonNull(p);return 2;}}
class SpellContainer {
 static void clear(ServerPlayer p){p.spellClears++;}
 static void clearCombat(ServerPlayer p){p.spellClears++;}
}
class ClassicControlService {static void reset(ServerPlayer p){p.controlResets++;}}
class PlayerEvent {
 record Clone(ServerPlayer getOriginal,ServerPlayer getEntity,boolean isWasDeath){}
 record PlayerChangedDimensionEvent(ServerPlayer getEntity){}
 record PlayerLoggedOutEvent(ServerPlayer getEntity){}
}
class CombatSession {Player resetOwner; void resetTarget(Player p){resetOwner=Objects.requireNonNull(p);}}
class GrazeCapability extends PlayerCapabilityTemplate {
 Player player; static final int SHARD=5,MAX_GRAZE=100;
 int hidden=99,step=2,invul=3,weak=4,life,bomb,power;
 int playerSpellHealth=9,playerSpellMaxHealth=10,playerSpellElapsedTicks=11,playerSpellDurationTicks=12,playerSpellCompletedHealth=8;
 int[] playerSpellHealthSegments={10};
 boolean playerSpellActive=true,trackedDanmakuCombat=true,spellMovementRestricted=true,lastSpellUsedThisCombat=true,spellInvulnerable=true;
 boolean forcedDanmakuCombat=true,certificationCombat,combatAdminBypass=true,statusInitialized=true,resourcesPrimed,dirty;
 boolean isInDanmakuCombat(){return forcedDanmakuCombat||certificationCombat||!sessions.isEmpty()||!playerOpponents.isEmpty();}
 void idle(){settleCombatIfIdle();}
 String activeNonSpellCardKey="old";
 Map<UUID,CombatSession> sessions=new HashMap<>(); Set<UUID> playerOpponents=new HashSet<>();
 Set<String> brokenSpellCards=new HashSet<>(Set.of("old"));
 static class Holder {GrazeCapability get(Player p){return GrazeCapability.get(p);}} static final Holder HOLDER=new Holder();
 int erasures; void clearPlayerOpponents(){playerOpponents.clear();}
 void sync(){Objects.requireNonNull(player);}
 int eraseEnemyDanmakuInRadius(Vec3 center,double radius,boolean sessionsOnly){
  if(center!=player.pos)throw new AssertionError("wrong cleanup owner"); erasures++;return 0;
 }
 CAP_METHODS
}
class GeneralEventHandlers {EVENT_METHODS}
public class CheckPlayerClone {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 public static void main(String[] args){
  var old=new ServerPlayer(); var next=new ServerPlayer(); var session=new CombatSession();
  old.data.sessions.put(UUID.randomUUID(),session);
  next.data.sessions.put(UUID.randomUUID(),new CombatSession());
  check(old.data.player==null && next.data.player==null,"fixture must start before owner init/tick");
  GeneralEventHandlers.onPlayerClone(new PlayerEvent.Clone(old,next,true));
  check(old.data.player==old && next.data.player==next,"early cleanup failed owner binding");
  check(old.data.erasures==1 && next.data.erasures==1,"old/new danmaku not cleared");
  check(session.resetOwner==old,"old target not released against original player");
  check(old.spellClears>0 && next.spellClears>0,"runtime cleanup omitted");
  check(old.data.sessions.isEmpty() && next.data.sessions.isEmpty(),"sessions survived death");
  PlayerCapabilityTemplate callback=next.data; callback.onClone(next,true);
  check(next.data.life==15 && next.data.bomb==15 && next.data.power==200,"L2Core callback did not reset resources");
  check(next.data.invul==0 && next.data.weak==0 && !next.data.trackedDanmakuCombat,"combat projection survived death");
  check(next.data.playerSpellHealthSegments.length==0 && next.data.playerSpellMaxHealth==0,"spell progress survived death");
  check(next.data.resourcesPrimed && next.data.dirty,"respawn defaults not marked initialized/dirty");
  var portal=new ServerPlayer(); portal.data.life=7;
  GeneralEventHandlers.onPlayerClone(new PlayerEvent.Clone(old,portal,false));
  PlayerCapabilityTemplate portalCallback=portal.data; portalCallback.onClone(portal,false);
  check(portal.data.player==portal && portal.data.life==7 && portal.spellClears==0,"non-death clone changed resources");
  var logout=new ServerPlayer(); GeneralEventHandlers.onPlayerLoggedOut(new PlayerEvent.PlayerLoggedOutEvent(logout));
  var dimension=new ServerPlayer(); GeneralEventHandlers.onPlayerChangedDimension(new PlayerEvent.PlayerChangedDimensionEvent(dimension));
  check(logout.data.erasures==1 && dimension.data.erasures==1,"early logout/dimension cleanup failed");
  check(logout.data.hidden==0 && dimension.data.hidden==0,"default cleanup must still reset transient progress");
  YHModConfig.provider=SpellPaymentProviders.POINTS;
  var payer=new ServerPlayer();payer.data.hidden=7;
  CertificationManager.INSTANCE.owner=payer;
  GeneralEventHandlers.onPlayerLoggedOut(new PlayerEvent.PlayerLoggedOutEvent(payer));
  payer.data.idle();
  check(payer.data.hidden==12 && payer.data.step==0,"logout cleanup erased the refunded progress");
  YHModConfig.provider="youkaishomecoming:experience";
  payer.data.idle();check(payer.data.hidden==0,"ordinary idle cleanup retained transient points");
  check(GrazeCapability.get(next)==next.data && next.data.life==15,"repeated access replaced/reset capability");
  System.out.println("PASS: pre-tick clone cleanup, old runtime release, L2Core callback dispatch, death defaults, non-death preservation, logout/dimension binding");
 }
}
'''.replace("CAP_METHODS", methods).replace("EVENT_METHODS", event_methods)
    with tempfile.TemporaryDirectory(prefix="gd-clone-") as directory:
        path = Path(directory) / "CheckPlayerClone.java"
        path.write_text(java, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", directory, str(path)], check=True)
        subprocess.run(["java", "-cp", directory, "CheckPlayerClone"], check=True)
    # SerialClass is deliberately not @Inherited: each concrete spawn-codec class needs it.
    for path in SOURCE.rglob("*.java"):
        source = path.read_text(encoding="utf-8")
        if re.search(r"class \w+ extends ShooterEntity\b", source):
            assert re.search(r"@(?:[\w.]+\.)?SerialClass\s+public class", source), str(path)
    print("PASS: concrete ShooterEntity subclasses declare SerialClass (source contract only)")


if __name__ == "__main__":
    main()
