"""Execute migrated sleep handlers and actual resource top-up with game adapters."""
from pathlib import Path
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method


def main():
    base = Path(__file__).resolve().parents[1] / 'src/main/java/vibe/liteming/gensokyodanmaku'
    source = (base / 'events/CombatSleepHandlers.java').read_text('utf-8')
    cap = (base / 'content/capability/GrazeCapability.java').read_text('utf-8')
    handlers = '\n'.join(method(source, s) for s in (
        'public static void onSleep(', 'public static void onWakeUp(',
        'public static void onLogout(', 'public static void onDimensionChange(',
        'public static void onClone(', 'public static void onServerStopping('))
    resources = '\n'.join(method(cap, s) for s in (
        'public void topUpResourcesToDefault(', 'private void applyDefaultResources('))
    java = r'''
import java.util.*;
class Level {boolean client;boolean isClientSide(){return client;}}
class Player {enum BedSleepingProblem {OTHER_PROBLEM,NOT_POSSIBLE_NOW}
 final UUID id=UUID.randomUUID();final Level level=new Level();final GrazeCapability cap=new GrazeCapability(this);
 int messages;UUID getUUID(){return id;}Level level(){return level;}
 void displayClientMessage(Object message,boolean overlay){messages++;}}
class GrazeCapability {
 RESOURCE_CONSTANTS
 static final Holder HOLDER=new Holder();
 static class Holder {GrazeCapability get(Player p){return p.cap;}}
 final Player player;GrazeCapability(Player p){player=p;}
 int life,bomb,power,clears,syncs,restores;boolean combat,resourcesPrimed,dirty;
 boolean isInDanmakuCombat(){return combat;}
 void clearCombatState(boolean erase){if(!erase)throw new AssertionError();clears++;combat=false;}
 void setForcedDanmakuCombat(boolean forced,boolean bypass){if(!forced||bypass)throw new AssertionError();combat=true;restores++;}
 void sync(){syncs++;}
 RESOURCES
}
class GrazeHelper {static boolean manual;static boolean isManualCombatMode(){return manual;}
 static int getInitialResource(Player p){return 3;}static int getInitialPower(Player p){return 1;}}
class YHLangData {static final YHLangData STG_NO_SLEEP=new YHLangData();Object get(){return this;}}
class CanPlayerSleepEvent {
 final Player player;Player.BedSleepingProblem problem;
 CanPlayerSleepEvent(Player p,Player.BedSleepingProblem value){player=p;problem=value;}
 Player getEntity(){return player;}Player.BedSleepingProblem getProblem(){return problem;}
 void setProblem(Player.BedSleepingProblem value){problem=value;}}
class PlayerWakeUpEvent {final Player player;final boolean immediate;
 PlayerWakeUpEvent(Player p,boolean i){player=p;immediate=i;}
 Player getEntity(){return player;}boolean wakeImmediately(){return immediate;}}
class PlayerEvent {final Player player;PlayerEvent(Player p){player=p;}Player getEntity(){return player;}
 static class PlayerLoggedOutEvent extends PlayerEvent {PlayerLoggedOutEvent(Player p){super(p);}}
 static class PlayerChangedDimensionEvent extends PlayerEvent {PlayerChangedDimensionEvent(Player p){super(p);}}
 static class Clone extends PlayerEvent {Clone(Player p){super(p);}Player getOriginal(){return player;}}}
class ServerStoppingEvent {}
public class CheckCombatSleep {
 static final Set<UUID> RESTORE_COMBAT_AFTER_SLEEP=new HashSet<>();
 HANDLERS
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static void sleep(Player p){onSleep(new CanPlayerSleepEvent(p,null));}
 static void wake(Player p,boolean immediate){onWakeUp(new PlayerWakeUpEvent(p,immediate));}
 public static void main(String[] args){
  Player a=new Player(),b=new Player();a.cap.combat=true;
  var blocked=new CanPlayerSleepEvent(a,null);onSleep(blocked);
  check(blocked.problem==Player.BedSleepingProblem.OTHER_PROBLEM&&a.messages==1,"automatic combat sleep allowed");
  check(a.cap.combat&&a.cap.clears==0,"rejected sleep cleared fight");
  GrazeHelper.manual=true;
  onSleep(new CanPlayerSleepEvent(a,Player.BedSleepingProblem.NOT_POSSIBLE_NOW));
  check(a.cap.combat&&RESTORE_COMBAT_AFTER_SLEEP.isEmpty(),"failed vanilla sleep cleared fight");
  sleep(a);check(!a.cap.combat&&a.cap.clears==1,"manual sleep did not suspend combat");
  wake(b,true);check(!b.cap.combat,"other player stole restoration");
  wake(a,true);check(a.cap.combat&&a.cap.restores==1&&a.cap.life==0,"interrupted sleep refilled resources");
  sleep(a);a.cap.bomb=30;a.cap.power=900;wake(a,false);
  check(a.cap.life==15&&a.cap.bomb==30&&a.cap.power==900,"full rest lowered resources or failed refill");
  check(a.cap.resourcesPrimed&&a.cap.dirty&&a.cap.restores==2,"rest flags/restoration missing");
  wake(a,true);check(a.cap.restores==2,"restored twice");
  sleep(a);onLogout(new PlayerEvent.PlayerLoggedOutEvent(a));wake(a,true);
  check(!a.cap.combat,"logout left stale restoration");
  a.cap.combat=true;sleep(a);onDimensionChange(new PlayerEvent.PlayerChangedDimensionEvent(a));wake(a,true);
  check(!a.cap.combat,"dimension change left stale restoration");
  a.cap.combat=true;sleep(a);onClone(new PlayerEvent.Clone(a));wake(a,true);
  check(!a.cap.combat,"clone left stale restoration");
  a.cap.combat=true;sleep(a);onServerStopping(new ServerStoppingEvent());
  check(RESTORE_COMBAT_AFTER_SLEEP.isEmpty(),"server stop left stale restoration");
  b.level.client=true;int syncs=b.cap.syncs;wake(b,false);
  check(b.cap.life==0&&b.cap.syncs==syncs,"client refilled resources");
  b.level.client=false;wake(b,false);check(b.cap.life==15&&!b.cap.combat,"idle rest forced combat or failed refill");
  System.out.println("PASS: automatic/manual combat sleep, interruption, resource floors, player isolation and lifecycle cleanup");
 }
}
'''
    java = java.replace('RESOURCES', resources).replace('HANDLERS', handlers)
    java = java.replace('RESOURCE_CONSTANTS', next(line.strip() for line in cap.splitlines()
                                                if 'static final int MAX_GRAZE =' in line))
    with tempfile.TemporaryDirectory(prefix='gd-combat-sleep-') as directory:
        path = Path(directory) / 'CheckCombatSleep.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'CheckCombatSleep'], check=True)


if __name__ == '__main__':
    main()
