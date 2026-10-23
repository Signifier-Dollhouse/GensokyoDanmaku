"""Run production retaliation/AI takeover and defeat state/packet code.

World collision, native Brain/goal execution and transport are adapters. These
checks do not validate live Mixins, GL movement or rendered model alignment.
"""
from pathlib import Path
import re
import subprocess
import tempfile
from check_spell_host_routing import method

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku'


def stripped(source):
    source = re.sub(r'(?m)^(?:package|import) .+;\s*', '', source)
    source = source.replace('@Nullable ', '')
    return re.sub(r'vibe\.liteming\.gensokyodanmaku(?:\.[a-z_]+)*\.([A-Z]\w*)', r'\1', source)


def main():
    driver = (BASE / 'content/spell/runtime/MobSpellDriver.java').read_text('utf-8')
    driver_methods = '\n'.join(method(driver, signature) for signature in (
        'public @Nullable LivingEntity targetEntity()',
        'private boolean validCombatTarget(',
        'public void onAttacked(DamageSource source)',
        'public boolean isControllingAi()',
        'public boolean tickControlledAi()',
    ))
    mixin = (BASE / 'mixin/MobSpellAiMixin.java').read_text('utf-8')
    takeover = method(mixin, 'private void gensokyoDanmaku$spellAi(').replace('(Mob) (Object) this', 'mob')
    state = stripped((BASE / 'content/effect/BeatenMobState.java').read_text('utf-8')).replace('public final class', 'final class')
    packet = stripped((BASE / 'content/effect/BeatenStateToClient.java').read_text('utf-8')).replace('public record', 'record')
    java = r'''
import java.util.*;
class CompoundTag {
 final Map<String,Number> values=new HashMap<>();
 int getInt(String key){return values.getOrDefault(key,0).intValue();}
 long getLong(String key){return values.getOrDefault(key,0L).longValue();}
 void putInt(String key,int n){values.put(key,n);}void putLong(String key,long n){values.put(key,n);}
}
record Dimension(String location){}
class Level {
 long time;String name="overworld";final Map<Integer,LivingEntity> entities=new HashMap<>();
 long getGameTime(){return time;}Dimension dimension(){return new Dimension(name);}
 LivingEntity getEntity(int id){return entities.get(id);}
}
class ServerLevel extends Level {}
class LivingEntity {
 static int nextId;final int id=++nextId;final String uuid=UUID.randomUUID().toString();
 Level level;boolean alive=true,removed,allied,beaten;double distance;
 final CompoundTag tag=new CompoundTag();
 LivingEntity(Level level){this.level=level;level.entities.put(id,this);}
 Level level(){return level;}boolean isAlive(){return alive;}boolean isRemoved(){return removed;}
 boolean isAlliedTo(LivingEntity entity){return entity.allied;}
 double distanceToSqr(LivingEntity entity){return entity.distance;}
 boolean hasEffect(Object effect){return beaten;}CompoundTag getPersistentData(){return tag;}
 int getId(){return id;}String getStringUUID(){return uuid;}
}
class Player extends LivingEntity {
 boolean creative,spectator;Player(Level level){super(level);}
}
class ServerPlayer extends Player {ServerPlayer(Level level){super(level);}}
class GrazeHelper {
 static final int SPELL_TARGET_RANGE=64;
 static boolean canReceiveDanmaku(Player p){return !p.creative&&!p.spectator&&!p.beaten;}
}
class Brain<T> {
 int stops;Runnable stopped=()->{};
 void stopAll(ServerLevel level,T entity){stops++;stopped.run();}
}
class Navigation {int stops;void stop(){stops++;}}
class LookControl {
 int ticks;LivingEntity target;void setLookAt(LivingEntity target,float x,float y){this.target=target;}
 void tick(){ticks++;}
}
enum MoverType {SELF}
record Vec3(double x,double y,double z){static final Vec3 ZERO=new Vec3(0,0,0);}
class Mob extends LivingEntity {
 final Brain<Mob> brain=new Brain<>();final Navigation navigation=new Navigation();final LookControl look=new LookControl();
 LivingEntity target;float xxa=1,yya=1,zza=1,speed=1;boolean ground,gravity=true,collideFloor;
 double y=10;int moves;Vec3 motion=new Vec3(1,1,1);
 Mob(Level level){super(level);}
 LivingEntity getTarget(){return target;}Brain<?> getBrain(){return brain;}
 Navigation getNavigation(){return navigation;}LookControl getLookControl(){return look;}
 void setSpeed(float value){speed=value;}boolean onGround(){return ground;}
 void setNoGravity(boolean value){gravity=!value;}void setDeltaMovement(Vec3 value){motion=value;}
 void move(MoverType type,Vec3 delta){moves++;y+=delta.y();if(collideFloor){ground=true;}}
}
record DamageSource(Object entity){Object getEntity(){return entity;}}
class SpellRuntime {boolean finished;boolean isFinished(){return finished;}}
class YHEffects {static final Effect BEATEN=new Effect();static class Effect{Object holder(){return this;}}}
class Proxy {LivingEntity target;LivingEntity targetEntity(){return target;}}
class MobSpellDriver {
 final LivingEntity host;LivingEntity retaliationTarget;boolean active=true,controllingAi,draining;
 SpellRuntime runtime=new SpellRuntime();final Proxy drainingProxy=new Proxy();
 MobSpellDriver(LivingEntity host){this.host=host;}
 boolean hasDrainingDanmaku(){return draining;}
 DRIVER
}
class WrappedGoal {
 boolean running=true;int stops;Runnable stopped=()->{};
 boolean isRunning(){return running;}void stop(){running=false;stops++;stopped.run();}
}
class GoalSelector {
 final List<WrappedGoal> goals=new ArrayList<>(List.of(new WrappedGoal()));
 List<WrappedGoal> getAvailableGoals(){return goals;}
}
class CallbackInfo {boolean canceled;void cancel(){canceled=true;}}
class MobSpellManager {
 static final Map<Mob,MobSpellDriver> drivers=new IdentityHashMap<>();
 static MobSpellDriver getDriver(Mob mob){return drivers.get(mob);}
}
class AiHook {
 final Mob mob;final GoalSelector goalSelector=new GoalSelector(),targetSelector=new GoalSelector();
 AiHook(Mob mob,MobSpellDriver driver){this.mob=mob;MobSpellManager.drivers.put(mob,driver);}
 boolean tick(){var info=new CallbackInfo();gensokyoDanmaku$spellAi(info);return info.canceled;}
 TAKEOVER
}
interface SerialPacketBase<T> {void handle(Player player);}
class GensokyoDanmaku {
 static final Handler HANDLER=new Handler();
 static class Handler {
  final List<BeatenStateToClient> tracking=new ArrayList<>(),direct=new ArrayList<>();
  void toTrackingPlayers(BeatenStateToClient packet,Mob mob){tracking.add(packet);}
  void toClientPlayer(BeatenStateToClient packet,ServerPlayer player){direct.add(packet);}
 }
}
class BeatenVisualManager {
 static int events;static void phaseChanged(Mob mob,int previous,int phase,long started){events++;}
}
STATE
PACKET
public class Check {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static void testAi(){
  var level=new ServerLevel();var host=new Mob(level);var player=new ServerPlayer(level);
  var driver=new MobSpellDriver(host);var hook=new AiHook(host,driver);
  check(!hook.tick(),"passive host lost native AI before an attack");
  driver.onAttacked(new DamageSource(player));
  check(driver.targetEntity()==player,"passive hit did not record attacker");
  final boolean[] fleeing={true};host.brain.stopped=()->fleeing[0]=false;
  check(hook.tick()&&!fleeing[0]&&host.brain.stops==1,"Brain flee behavior not stopped on takeover");
  check(hook.goalSelector.goals.getFirst().stops==1&&hook.targetSelector.goals.getFirst().stops==1,
    "native goal selectors not stopped on takeover");
  check(host.navigation.stops==1&&host.speed==0&&host.xxa==0&&host.yya==0&&host.zza==0,
    "stale navigation/control input survived takeover");
  check(host.look.target==player&&host.look.ticks==1,"look control not maintained during takeover");
  check(hook.tick()&&host.brain.stops==1&&host.look.ticks==2,"takeover repeatedly stopped Brain");
  player.distance=65*65;check(!hook.tick()&&!driver.isControllingAi(),"out-of-range target kept native AI canceled");
  player.distance=0;player.creative=true;check(driver.targetEntity()==null&&!hook.tick(),"creative player became combat target");
  player.creative=false;player.spectator=true;check(driver.targetEntity()==null,"spectator became combat target");
  player.spectator=false;player.beaten=true;check(driver.targetEntity()==null,"beaten player became combat target");
  player.beaten=false;player.allied=true;check(driver.targetEntity()==null,"allied target accepted");player.allied=false;
  player.level=new ServerLevel();check(driver.targetEntity()==null,"cross-world target accepted");player.level=level;
  player.removed=true;check(driver.targetEntity()==null,"removed target accepted");player.removed=false;
  player.alive=false;check(driver.targetEntity()==null,"dead target accepted");player.alive=true;
  driver.retaliationTarget=null;driver.onAttacked(new DamageSource(host));check(driver.targetEntity()==null,"self hit accepted");
  var friend=new Mob(level);friend.allied=true;driver.onAttacked(new DamageSource(friend));
  check(driver.targetEntity()==null,"allied attacker accepted");
  driver.onAttacked(new DamageSource(null));check(driver.targetEntity()==null,"environment damage invented a target");
  host.target=player;hook.goalSelector.goals.getFirst().stopped=()->host.target=null;
  check(hook.tick()&&driver.targetEntity()==player,"goal stop cleared the adopted native target");
  host.beaten=true;check(!hook.tick(),"beaten host continued combat AI");host.beaten=false;
  driver.runtime.finished=true;check(!hook.tick(),"finished spell continued combat AI");driver.runtime.finished=false;
  driver.active=false;check(!hook.tick(),"stopped spell continued combat AI");
  driver.retaliationTarget=null;driver.onAttacked(new DamageSource(player));
  check(driver.retaliationTarget==null,"inactive driver captured attacker");
  driver.active=true;driver.runtime=null;check(!hook.tick(),"missing runtime canceled native AI");
  driver.draining=true;driver.drainingProxy.target=friend;
  check(driver.targetEntity()==friend,"retaliation changed death-drain target routing");
 }
 static void testBeaten(){
  var level=new ServerLevel();var mob=new Mob(level);var player=new ServerPlayer(level);
  level.time=100;BeatenMobState.begin(mob);
  check(BeatenMobState.phase(mob)==BeatenMobState.DEFEAT&&BeatenMobState.phaseTicks(mob)==0,
    "defeat phase did not start on server clock");
  BeatenMobState.begin(mob);check(mob.brain.stops==1&&GensokyoDanmaku.HANDLER.tracking.size()==1,
    "repeated effect tick restarted state/Brain");
  level.time=119;BeatenMobState.tick(mob);check(BeatenMobState.phase(mob)==1,"defeat ended early");
  level.time=120;BeatenMobState.tick(mob);check(BeatenMobState.phase(mob)==2,"defeat never entered falling");
  level.time=121;BeatenMobState.tick(mob);
  check(mob.y<10&&mob.gravity&&mob.motion.equals(Vec3.ZERO),"hover velocity won over server-controlled fall");
  mob.ground=true;level.time=125;BeatenMobState.tick(mob);check(BeatenMobState.phase(mob)==2,"landing skipped minimum fall phase");
  level.time=126;BeatenMobState.tick(mob);check(BeatenMobState.phase(mob)==3,"grounded fall did not enter prone");
  level.time=1000;BeatenMobState.tick(mob);check(BeatenMobState.phase(mob)==3,"prone expired before effect");
  BeatenMobState.syncToPlayer(mob,player);
  var late=GensokyoDanmaku.HANDLER.direct.getLast();
  check(late.phase()==3&&late.startedAt()==126,"late tracker lost original phase clock");
  mob.ground=false;BeatenMobState.tick(mob);check(BeatenMobState.phase(mob)==2,"removed floor left prone mob suspended");
  level.time=1007;BeatenMobState.tick(mob);check(BeatenMobState.phase(mob)==2,"airborne mob inferred a landing from duration");
  BeatenMobState.clear(mob);check(BeatenMobState.phase(mob)==0,"recovery did not clear/sync phase");
  int sent=GensokyoDanmaku.HANDLER.tracking.size();BeatenMobState.clear(mob);
  check(GensokyoDanmaku.HANDLER.tracking.size()==sent,"recovery duplicated clear packet");
  int direct=GensokyoDanmaku.HANDLER.direct.size();BeatenMobState.syncToPlayer(mob,player);
  check(GensokyoDanmaku.HANDLER.direct.size()==direct,"unaffected tracker sent stale defeat");
  var client=new Level();var clientMob=new Mob(client);var observer=new Player(client);
  var update=new BeatenStateToClient(clientMob,2,995);update.handle(observer);
  check(BeatenMobState.phase(clientMob)==2&&BeatenVisualManager.events==1,"client did not project server phase");
  update.handle(observer);check(BeatenVisualManager.events==1,"heartbeat replayed defeat effect");
  new BeatenStateToClient(clientMob.id,"other-uuid","overworld",3,999).handle(observer);
  new BeatenStateToClient(clientMob.id,clientMob.uuid,"the_nether",3,999).handle(observer);
  new BeatenStateToClient(-1,clientMob.uuid,"overworld",3,999).handle(observer);
  check(BeatenMobState.phase(clientMob)==2,"stale entity/world packet changed phase");
 }
 public static void main(String[] args){
  testAi();testBeaten();
  System.out.println("PASS: passive retaliation, Brain/goal takeover once, target filters, AI release; defeat/fall/prone, floor removal, tracking sync and packet guards");
 }
}
'''
    java = java.replace('DRIVER', stripped(driver_methods)).replace('TAKEOVER', takeover)
    java = java.replace('STATE', state).replace('PACKET', packet)
    with tempfile.TemporaryDirectory(prefix='gd-ai-beaten-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main()
