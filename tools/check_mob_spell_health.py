"""Execute production driver health, damage routing, init and victory methods.

World, NeoForge, runtime transitions and loot invocation use small adapters.
This verifies orchestration, not the actual Minecraft damage engine/Mixin chain.
"""
from pathlib import Path
import re
import subprocess
import tempfile
from check_spell_host_routing import method

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku'


def simple(source):
    source = source.replace('@Nullable ', '')
    return re.sub(r'(?:vibe\.liteming\.gensokyodanmaku|net\.minecraft|net\.neoforged)(?:\.[a-z_]+)*\.([A-Z]\w*)', r'\1', source)


def main():
    driver = (BASE / 'content/spell/runtime/MobSpellDriver.java').read_text('utf-8')
    driver_methods = '\n'.join(method(driver, signature) for signature in (
        'public void initializeSpellHealth(int maxHealth)',
        'public boolean hasSpellHealth()',
        'public float healthRatio()',
        'public float hurtSpell(DamageSource source, float damage)',
        'public void settleSpellHealthTimeout()',
        'private boolean settleSpellDefeat(DamageSource source)',
        'public void stop(boolean eraseProjectiles)',
        'private void resetSpellProgress()',
        'private PvpDanmakuStatusToClient spellStatePacket()',
    ))
    action = (BASE / 'content/spell/action/SetSpellHealthAction.java').read_text('utf-8')
    init = method(action, 'public void execute(SpellContext ctx)') + '\n' + method(action, 'private static int clamp(')
    helper = (BASE / 'content/capability/GrazeHelper.java').read_text('utf-8')
    victory = method(helper, 'public static boolean tryDanmakuDefeat(')
    events = (BASE / 'events/GeneralEventHandlers.java').read_text('utf-8')
    damage = method(events, 'public static void dispatchSpellDamage(')
    context = (BASE / 'content/spell/runtime/SpellContext.java').read_text('utf-8')
    ratio = method(context, 'public static float healthRatioOf(LivingEntity entity)')
    beaten = (BASE / 'content/effect/BeatenEffect.java').read_text('utf-8')
    fairy_rules = re.search(r'private static final Set<ResourceLocation> NO_BEATEN_FAIRIES[\s\S]*?;', beaten).group()
    fairy_rules += '\n' + method(beaten, 'public static void denyFairyBeaten(')
    java = r'''
import java.util.*;
class Level {boolean isClientSide(){return false;}}
class ServerLevel extends Level {}
class Entity {final UUID id=UUID.randomUUID();UUID getUUID(){return id;}int getId(){return id.hashCode();}}
class LivingEntity extends Entity implements LivingEntityLootInvoker {
 float hp=20,maximum=20,absorption,lastHurt;int loot;boolean beaten,acceptBeaten=true;
 String type="test:mob";Player lastPlayer;final Level level=new ServerLevel();
 String getType(){return type;}
 Level level(){return level;}float getHealth(){return hp;}float getMaxHealth(){return maximum;}
 void setHealth(float hp){this.hp=hp;}void setLastHurtByPlayer(Player p){lastPlayer=p;}
 float getAbsorptionAmount(){return absorption;}boolean hasEffect(Object effect){return beaten;}
 boolean addEffect(MobEffectInstance effect){
  var event=new MobEffectEvent.Applicable(this,effect);BeatenEffect.denyFairyBeaten(event);
  if(event.result==MobEffectEvent.Applicable.Result.DO_NOT_APPLY)return false;
  if(effect.effect()!=YHEffects.BEATEN.holder())return true;
  if(!acceptBeaten)return false;beaten=true;maximum=10;return true;
 }
 String getDisplayName(){return "caster";}
 DamageSources damageSources(){return new DamageSources();}
 void hurt(DamageSource s,float damage){lastHurt=damage;}
 public void gensokyoDanmaku$dropAllDeathLoot(ServerLevel level,DamageSource source){
  if(level!=this.level)throw new AssertionError("loot received a different world");loot++;}
}
interface LivingEntityLootInvoker {void gensokyoDanmaku$dropAllDeathLoot(ServerLevel level,DamageSource source);}
class Mob extends LivingEntity {}
class Player extends LivingEntity {final GrazeCapability cap=new GrazeCapability();}
class ServerPlayer extends Player {}
class SpellCertificationEntity extends LivingEntity {}
record DamageSource(Entity entity){Entity getEntity(){return entity;}}
class DamageSources {
 DamageSource playerAttack(Player p){return new DamageSource(p);}DamageSource generic(){return new DamageSource(null);}
}
record MobEffectInstance(Object effect,int duration,int amplifier){Object getEffect(){return effect;}}
record ResourceLocation(String namespace,String path){
 static ResourceLocation fromNamespaceAndPath(String namespace,String path){return new ResourceLocation(namespace,path);}
}
class BuiltInRegistries {
 static final Registry ENTITY_TYPE=new Registry();static class Registry{
  ResourceLocation getKey(String id){var parts=id.split(":");return new ResourceLocation(parts[0],parts[1]);}
 }
}
class MobEffectEvent {static class Applicable {
 enum Result{DEFAULT,APPLY,DO_NOT_APPLY}Result result=Result.DEFAULT;
 final LivingEntity entity;final MobEffectInstance effect;
 Applicable(LivingEntity entity,MobEffectInstance effect){this.entity=entity;this.effect=effect;}
 LivingEntity getEntity(){return entity;}MobEffectInstance getEffectInstance(){return effect;}
 void setResult(Result result){this.result=result;}
}}
class BeatenEffect {FAIRY_RULES}
class YHEffects {static final Effect BEATEN=new Effect();static class Effect{Object holder(){return this;}}}
class YHModConfig {static final YHModConfig COMMON=new YHModConfig();final Value beatenDurationTicks=new Value();static class Value{int get(){return 1500;}}}
class YsmSpellHints {static void clearRuntime(Object runtime){}}
enum DanmakuDeathMode {CLEAR,DRAIN}
class DrainProxy {void cleanup(){}}
class Holder {int cleanups;void cleanup(LivingEntity host){cleanups++;}}
class SpellRuntime {
 int max=0,breaks,hooks,resets;boolean transition,finished;
 Runnable onBreak=()->{},onDamage=()->{};
 int getSpellMaxHealth(){return max;}boolean isFinished(){return finished;}
 void hurt(MobSpellDriver d,DamageSource s,float amount){hooks++;onDamage.run();}
 void setSpellHealth(int max,int duration,Object timeout,Object onBreak){this.max=max;}
 void clearSpellHealth(){max=0;}void reset(){max=0;resets++;}
 boolean triggerSpellHealthBreak(MobSpellDriver d,DamageSource s){breaks++;max=0;if(transition)onBreak.run();return transition;}
}
class MobSpellDriver {
 final LivingEntity host;SpellRuntime runtime=new SpellRuntime();float spellHealth;boolean active=true,controllingAi;
 LivingEntity retaliationTarget;int attacks;
 DanmakuDeathMode deathMode=DanmakuDeathMode.CLEAR;DrainProxy drainingProxy;boolean hasDrainingDanmaku(){return false;}
 int syncs,spellTickCount,circleClears,sessionCloses;LivingEntity target=new ServerPlayer();
 final Holder danmakuHolder=new Holder();
 MobSpellDriver(LivingEntity host){this.host=host;}
 SpellRuntime getSpellRuntime(){return runtime;}LivingEntity targetEntity(){return target;}
 void onAttacked(DamageSource source){attacks++;}
 void syncSpellState(){syncs++;}void clearTemporarySpellCircle(){circleClears++;}
 void closeCombatSession(){sessionCloses++;}void stop(){stop(true);}
 PvpDanmakuStatusToClient packet(){return spellStatePacket();}
 DRIVER
}
record PvpDanmakuStatusToClient(int spellHealth,boolean active){
 static PvpDanmakuStatusToClient clear(int id){return new PvpDanmakuStatusToClient(0,false);}
 static PvpDanmakuStatusToClient spell(LivingEntity host,SpellRuntime rt,int hp){return new PvpDanmakuStatusToClient(hp,true);}
}
class MobSpellManager {
 static final Map<LivingEntity,MobSpellDriver> drivers=new IdentityHashMap<>();
 static MobSpellDriver getDriver(LivingEntity e){return drivers.get(e);}
}
class LivingDamageEvent {static class Pre {
 final LivingEntity host;final DamageSource source;final float original;float damage;
 Pre(LivingEntity e,DamageSource source,float damage){host=e;this.source=source;original=this.damage=damage;}
 LivingEntity getEntity(){return host;}DamageSource getSource(){return source;}
 float getOriginalDamage(){return original;}float getNewDamage(){return damage;}void setNewDamage(float damage){this.damage=damage;}
}}
class Events {DAMAGE}
class NumberProvider {double value;NumberProvider(double n){value=n;}double get(SpellContext c){return value;}}
record SpellContext(MobSpellDriver host){SpellRuntime runtime(){return host.getSpellRuntime();} HEALTH_RATIO}
class Init {
 enum Mode {SET,CLEAR}Mode mode=Mode.SET;NumberProvider health=new NumberProvider(50),duration=new NumberProvider(100);
 Optional<Object> onTimeout=Optional.empty(),onBreak=Optional.empty();
 INIT
}
class GrazeCapability {
 static final Holder HOLDER=new Holder();boolean session;int ends;final List<String> events=new ArrayList<>();
 static class Holder {GrazeCapability get(Player p){return p.cap;}}
 boolean isInSession(UUID id){return session;}
 Snapshot snapshotOpponents(){return new Snapshot(List.of(),List.of());}
 void stopSession(UUID id,StgCombatEvent.SessionEndReason why){if(session){session=false;ends++;events.add("end:"+why);}}
 record Snapshot(List<UUID> ids,List<LivingEntity> entities){}
}
class StgCombatEvent {
 enum SessionEndReason{VICTORY,CLEARED}
 record Victory(ServerPlayer player,LivingEntity defeated,List<UUID> ids,List<LivingEntity> entities){}
}
class NeoForge {static final Bus EVENT_BUS=new Bus();static class Bus{
 void post(StgCombatEvent.Victory event){event.player().cap.events.add("victory:"+event.player().cap.session);}
}}
class GrazeHelper {VICTORY}
public class Check {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static MobSpellDriver driver(LivingEntity host){var d=new MobSpellDriver(host);MobSpellManager.drivers.put(host,d);new Init().execute(new SpellContext(d));return d;}
 static float hit(MobSpellDriver driver,DamageSource source,float damage){
  var event=new LivingDamageEvent.Pre(driver.host,source,damage);Events.dispatchSpellDamage(event);return event.damage;
 }
 public static void main(String[] args){
  var attacker=new ServerPlayer();var source=new DamageSource(attacker);
  var host=new Mob();var d=driver(host);var rt=d.runtime;
  check(d.spellHealth==50 && d.packet().spellHealth()==50,"spellcard_init did not initialize authoritative bar");
  check(hit(d,source,12.5f)==0 && d.spellHealth==37.5f && host.hp==20,"spell hit leaked to vanilla HP");
  check(rt.hooks==1 && rt.breaks==0 && d.packet().spellHealth()==38,"damage hook or fractional progress incorrect");
  check(d.attacks==1,"spell-health absorption prevented passive retaliation");
  check(Math.abs(d.healthRatio()-1.875f)<0.0001f,"health expressions read vanilla HP instead of combat progress");
  check(SpellContext.healthRatioOf(host)==d.healthRatio() && SpellContext.healthRatioOf(new Mob())==1,"context missed driver or changed vanilla fallback");
  host.absorption=6;
  check(hit(d,source,10)==6 && d.spellHealth==33.5f,"absorption deducted twice or damaged spell bar");
  host.absorption=99;check(hit(d,source,10)==10 && d.spellHealth==33.5f,"fully absorbed hit damaged bar");host.absorption=0;
  rt.transition=true;rt.onBreak=()->{rt.max=80;d.initializeSpellHealth(80);};
  check(hit(d,source,100)==0 && d.spellHealth==80 && d.active && d.runtime==rt,"on_break did not preserve host/new phase");
  check(rt.breaks==1 && !host.beaten && host.loot==0,"phase transition incorrectly settled fight");
  rt.transition=false;attacker.cap.session=true;
  check(hit(d,source,100)==0 && host.beaten && host.hp==host.maximum,"terminal session did not enter beaten");
  check(!d.active && d.runtime==null && d.danmakuHolder.cleanups==1,"terminal spell kept emitting");
  check(host.loot==1 && host.lastPlayer==attacker && attacker.cap.ends==1,"victory loot/session ownership lost");
  check(attacker.cap.events.equals(List.of("victory:true","end:VICTORY")),"victory posted after session removal");
  for(String type:List.of("gensokyolegacy:plain_fairy","touhou_little_maid:fairy")){
   var fairy=new Mob();fairy.type=type;
   var effect=new MobEffectInstance(YHEffects.BEATEN.holder(),100,0);
   var applied=new MobEffectEvent.Applicable(fairy,effect);applied.result=MobEffectEvent.Applicable.Result.APPLY;
   BeatenEffect.denyFairyBeaten(applied);
   check(applied.result==MobEffectEvent.Applicable.Result.DO_NOT_APPLY,"fairy forced-apply bypassed immunity: "+type);
   check(fairy.addEffect(new MobEffectInstance(new Object(),100,0)),"fairy immunity blocked unrelated effects: "+type);
   fairy.beaten=true;BeatenEffect.denyFairyBeaten(new MobEffectEvent.Applicable(fairy,effect));
   check(fairy.beaten,"applicability handler cleared saved beaten state: "+type);fairy.beaten=false;
   var fairyDriver=driver(fairy);attacker.cap.session=true;
   check(hit(fairyDriver,source,100)==20&&!fairy.beaten&&!fairyDriver.active&&fairy.loot==0,
     "fairy terminal spell did not fall back to ordinary death: "+type);
   check(!attacker.cap.session,"fairy death left a combat session: "+type);
   var timeoutFairy=new Mob();timeoutFairy.type=type;var fairyTimeout=driver(timeoutFairy);
   fairyTimeout.target=attacker;attacker.cap.session=true;
   fairyTimeout.settleSpellHealthTimeout();
   check(timeoutFairy.lastHurt==Float.MAX_VALUE&&!timeoutFairy.beaten&&!fairyTimeout.active,
     "fairy timeout entered beaten or failed to settle: "+type);
   check(!attacker.cap.session,"fairy timeout left a combat session: "+type);
  }
  for(String type:List.of("touhou_little_maid:maid","gensokyolegacy:cirno","minecraft:cow")){
   var unaffected=new Mob();unaffected.type=type;
   check(unaffected.addEffect(new MobEffectInstance(YHEffects.BEATEN.holder(),100,0)),"fairy exclusion spread to "+type);
  }
  var outside=driver(new Mob());check(hit(outside,source,100)==20 && !outside.host.beaten,"outside-combat terminal damage was swallowed");
  var immune=driver(new Mob());immune.host.acceptBeaten=false;attacker.cap.session=true;
  check(hit(immune,source,100)==20 && immune.host.loot==0,"beaten immunity prevented terminal death or duplicated loot");
  var timeout=driver(new Mob());timeout.target=attacker;attacker.cap.session=true;
  timeout.settleSpellHealthTimeout();check(timeout.host.beaten && timeout.host.lastHurt==0 && !timeout.active,"timeout ignored STG settlement");
  var timeoutOutside=driver(new Mob());timeoutOutside.target=null;timeoutOutside.settleSpellHealthTimeout();
  check(timeoutOutside.host.lastHurt==Float.MAX_VALUE && !timeoutOutside.active,"timeout without player never settled");
  var player=driver(new ServerPlayer());check(!player.hasSpellHealth(),"driver stole player life/bomb shield");
  player.settleSpellHealthTimeout();check(player.host.lastHurt==0,"player-host timeout killed player");
  var invalid=driver(new Mob());check(invalid.hurtSpell(source,Float.NaN)==0 && invalid.spellHealth==50,"NaN corrupted health");
  var reset=driver(new Mob());reset.spellTickCount=40;reset.target=null;
  reset.resetSpellProgress();check(reset.spellHealth==0 && reset.spellTickCount==0 && reset.runtime.resets==1 && !reset.packet().active(),"lost-target reset left stale progress");
  var clear=driver(new Mob());var action=new Init();action.mode=Init.Mode.CLEAR;action.execute(new SpellContext(clear));
  check(!clear.hasSpellHealth() && hit(clear,source,3)==3,"clear mode left an invisible shield");
  var switched=driver(new Mob());switched.runtime.onDamage=()->{switched.runtime=null;};
  check(hit(switched,source,5)==5,"on_damage stop left damage routing on stale runtime");
  System.out.println("PASS: health/damage, victory/beaten/loot, fairy admission and death/timeout fallback, saved-state preservation, player isolation, clear and reset");
 }
}
'''
    java = java.replace('DRIVER', simple(driver_methods)).replace('DAMAGE', simple(damage))
    java = java.replace('class GrazeHelper {VICTORY}', 'class GrazeHelper {' + simple(victory) + '}')
    java = java.replace('INIT', simple(init))
    java = java.replace('HEALTH_RATIO', simple(ratio))
    java = java.replace('FAIRY_RULES', fairy_rules)
    # Allow this harness's main to inspect reset results without reflection.
    java = java.replace('private void resetSpellProgress()', 'void resetSpellProgress()')
    with tempfile.TemporaryDirectory(prefix='gd-mob-spell-health-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main()
