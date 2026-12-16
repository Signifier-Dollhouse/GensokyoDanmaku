"""Exercise production settlement methods with synchronous event and persistence faults.

Run locally or pass the root of the Forge maintenance fork for parity checks.
No world, loader, or network is started.
"""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

from check_spell_host_routing import method


def main(repo):
    java_root = repo / 'src/main/java'
    root = next(java_root.glob('**/content/spell/certification/CertificationService.java')).parents[3]
    cert = root / 'content/spell/certification'
    startup = (cert / 'CertificationService.java').read_text('utf-8')
    controller = (cert / 'CertificationController.java').read_text('utf-8')
    reason = (cert / 'CertificationFailReason.java').read_text('utf-8')
    service = (cert / 'CertifiedSpellRewardService.java').read_text('utf-8')
    cap = (root / 'content/capability/GrazeCapability.java').read_text('utf-8')
    container = (root / 'content/spell/item/SpellContainer.java').read_text('utf-8')
    api = (root / 'compat/stg/YHStgApi.java').read_text('utf-8')
    router = (root / 'content/spell/payment/SpellPaymentRouter.java').read_text('utf-8')
    quote = (cert / 'CertificationQuote.java').read_text('utf-8')
    methods = '\n'.join(method(controller, name) for name in (
        'public void abort()', 'public void abortIfUnfinished()', 'void onIssueFailed()', 'private void fail(', 'private boolean isTerminal()',
        'public void onDisconnect()', 'private void cleanup(',
        'private void tickPrepare(', 'private void tickActive(', 'public void onProjectileContact(',
        'public void onSpellTimeout()', 'public void onTransitionFailed()',
        'private void refund()', 'private void returnDraft(', 'private void success('))
    # Omit the platform-specific defeat animation only.
    methods = re.sub(r'e\.addEffect\(new net\.minecraft.*?20, 0\)\);', '', methods, flags=re.S)
    parts = {
        'REASONS': reason.split('enum CertificationFailReason {')[1].split('private final String')[0],
        'CONTROLLER_BODY': methods,
        'SPAWN_METHOD': method(startup, 'private static boolean spawnTrial(').replace('net.minecraft.world.entity.ai.attributes.Attributes.', 'Attributes.'),
        'ISSUE_METHOD': method(service, 'static Issue issue('),
        'RETURN_DRAFT': method(service, 'static boolean returnDraft('),
        'REFUND_METHOD': method(router, 'public static void refund('),
        'FAILURE_REFUND': method(quote, 'public long failureRefund(') if 'public long failureRefund(' in quote else '',
        'END_METHOD': method(container, 'public static void onProxyEnded('),
        'LOCK_METHODS': method(cap, 'public boolean isSpellCardUnavailable(') + method(cap, 'public void disableSpellCardForCombat('),
        'API_METHODS': '\n'.join(method(api, name) for name in ('public static void addBomb(',
            'private static void addResource(', 'private static void addResourceRaw(',
            'private static int toInternalDelta(', 'private static int clampInternal(', 'private static int clampInternalDelta(')),
        'RESOURCE_SCALE': re.search(r'private static final int RESOURCE_UNIT = .*?;', api).group(),
    }
    java = r'''
import java.util.*;
import java.io.IOException;
import java.math.BigDecimal;
@interface Nullable {}
class Log {void error(String s,Object... args){if(s.contains("refund"))Check.refundErrors++;}}
class GensokyoDanmaku {static Log LOGGER=new Log();}
class YoukaisHomecoming extends GensokyoDanmaku {}
class YHLangData {
 static final Text CERT_ACTIVE=new Text(), CERT_ACTIVE_INFINITE=new Text(), CERT_SUCCESS=new Text(), CERT_FAIL=new Text(), CERT_ISSUE_PAYMENT_FAIL=new Text(), SPELL_BROKEN_UNAVAILABLE=new Text();
 static class Text {Text get(Object... args){return this;}}
}
class YHModConfig {
 static final YHModConfig COMMON=new YHModConfig();
 final java.util.function.Supplier<Double> certificationFixedArenaHalfSize=()->16.0;
 final java.util.function.Supplier<Double> certificationMaxDisplacementPerTick=()->8.0;
 final java.util.function.Supplier<Double> certificationRefundOnFailure=()->Check.refundRatio;
}
class ServerLevel {
 List<ServerPlayer> players=new ArrayList<>();List<ServerPlayer> players(){return players;}
 final Random random=new Random(0);
 boolean addFreshEntity(SpellCertificationEntity e){
  if(Check.fault.equals("removed"))e.discard();
  if(Check.fault.equals("throwJoin"))throw new IllegalStateException();
  return !Check.fault.equals("refused");
 }
}
class ServerPlayer {
 final ServerLevel server=new ServerLevel(); final UUID id=UUID.randomUUID();
 final GrazeCapability cap=new GrazeCapability(); int successMessages;
 ServerPlayer(){server.players.add(this);cap.player=this;}
 ServerPlayer position(){return this;}double distanceToSqr(Object p){return 0;}
 UUID getUUID(){return id;} boolean isAlive(){return true;} ServerLevel level(){return server;}
 void displayClientMessage(Object text,boolean bar){if(text==YHLangData.CERT_SUCCESS)successMessages++;}
}
enum SpellCardType {NORMAL,LAST_SPELL,TIMEOUT_SPELL}
record DanmakuProxyEntity(SpellCardType cardType,boolean isCertifiedCard,String cardKey) {
 enum EndReason {TIMEOUT,PLAYER_CANCEL,SPELL_BREAK,EXTERNAL_ABORT}
}
class GrazeCapability {
 Object player;boolean dirty,inCombat=true;int bomb=12,life=15;
 final Set<String> brokenSpellCards=new HashSet<>();
 static final Holder HOLDER=new Holder();static class Holder {GrazeCapability get(ServerPlayer p){return p.cap;}}
 int getBomb(){return bomb;} boolean isInDanmakuCombat(){return inCombat;}
 void defeat(Object source){life=0;}void sync(){}
 LOCK_METHODS
}
class StgResourceEvent {enum Resource {BOMB,POINTS}}
class YHStgApi {
 RESOURCE_SCALE
 static Runnable callback=()->{};
 static GrazeCapability cap(ServerPlayer p){return p.cap;}
 static int getInternal(GrazeCapability c,StgResourceEvent.Resource r){return c.bomb;}
 static void setResource(ServerPlayer p,StgResourceEvent.Resource r,int amount){p.cap.bomb=amount;callback.run();}
 static void addPointsResource(ServerPlayer p,int n){throw new AssertionError();}
 API_METHODS
}
class SpellContainer {static void clear(ServerPlayer p){}static void clearActiveSpellCards(ServerPlayer p){} END_METHOD}
class Attributes {static final Object MAX_HEALTH=new Object();}
class GDMEntities {static java.util.function.Supplier<Object> SPELL_CERTIFICATION=Object::new;}
class YHEntities extends GDMEntities {}
class PvpDuelService {static void clear(ServerPlayer p){}}
class SpellDefinition {String id="id";}
class SpellHash {static String canonicalBundleHash(Object definitions){return "hash";}}
class CertificationQuote {
 String quoteId(){return "quote";}String definitionHash(){return "hash";}
 CertificationQuote healthPlan(){return this;}Object definitions(){return this;}int durationTicks(){return 100;}
 double arenaHalfSize(){return 16;}Object draftBudget(){return this;}
}
class CertificationManager {
 static CertificationManager INSTANCE=new CertificationManager();Controller current;
 SpellDefinition getQuoteDefinition(String id){return Check.fault.equals("missing")?null:new SpellDefinition();}
 boolean register(ServerPlayer p,Controller c){if(Check.fault.startsWith("busy"))return false;current=c;return true;}
 void remove(UUID id,Controller c){if(current==c)current=null;}
}
class CertificationService {
 static final Log LOGGER=new Log();
 static boolean inRealBattle(ServerPlayer p){return false;} static int clampDuration(int i){return i;}
 static boolean quoteStillValid(ServerPlayer p,CertificationQuote q,boolean require){return !Check.fault.equals("stale");}
 static ItemStack consumeDraft(ServerPlayer p,String id,Object budget){Check.log.add("take");return new ItemStack();}
 static void returnConsumedDraft(ServerPlayer p,ItemStack draft){if(draft!=null)Check.log.add("draft");}
 static boolean start(){return spawnTrial(Check.trial.author,new CertificationQuote(),Check.startPayment(),10,true,true);}
 SPAWN_METHOD
}
class SpellRuntime {
 int ticks; SpellRuntime(Object d,java.util.function.Function<Object,Object> resolve,Object plan){}
 int getTotalTick(){return ticks;}boolean isFinished(){return false;}
}
enum CertificationState {DEPOSIT_PAID,ACTIVE,PREPARE,FAILED,SUCCESS,ABORTED,SYSTEM_ERROR}
enum CertificationFailReason {
 REASONS
 final String id;final boolean full;
 CertificationFailReason(String id,boolean full){this.id=id;this.full=full;}
 boolean fullRefund(){return full;}String id(){return id;}String displayName(){return id;}
}
class ItemStack {static final ItemStack EMPTY=new ItemStack();}
enum SpellCostContext {CERTIFICATION_START,CERTIFICATION_ISSUE}
record PaymentReceipt(UUID receiptId,Provider provider,SpellCostContext context,long amount,String payload) {
 PaymentReceipt(Provider provider,SpellCostContext context,long amount){this(UUID.randomUUID(),provider,context,amount,"");}
}
class Provider {
 void refund(ServerPlayer p,PaymentReceipt r){
  if(r.context()==SpellCostContext.CERTIFICATION_START){
   Check.check(r.receiptId().equals(Check.startId) && r.payload().equals("start-token"),"lost original receipt");
  }
  Check.log.add("refund"+r.amount());
  if(!Check.starting || CertificationManager.INSTANCE.current!=null)Check.trial.abort();
  if(Check.fault.endsWith("ThrowRefund"))throw new IllegalStateException("provider after side effect");
 }
}
record PaymentResult(boolean success,PaymentReceipt receipt) {}
class SpellPaymentRouter {
 static PaymentResult payQuoted(ServerPlayer p,Long fee){return pay(p,fee,SpellCostContext.CERTIFICATION_ISSUE);}
 static PaymentResult pay(ServerPlayer p,long n,SpellCostContext context){
  if(Check.fault.equals("payment"))return new PaymentResult(false,null);
  Check.log.add("paid");
  if(Check.fault.equals("removeDuringIssue"))Check.trial.entity.discard();
  return new PaymentResult(true,new PaymentReceipt(new Provider(),context,n));
 }
 REFUND_METHOD
}
record SpellCertificate(UUID certificateId) {}
class CertifiedSpellStorage {
 static void saveBundle(Object server,Object cert,Object plan)throws IOException{
  if(Check.fault.equals("bundle"))throw new IOException();
 }
}
class PendingRewardStorage {
 static void save(Object server,UUID owner,UUID id,ItemStack item,SpellCertificate cert)throws IOException{
  if(cert==null){Check.log.add("draft");return;}
  if(Check.fault.startsWith("storage"))throw new IOException();Check.log.add("saved");
 }
 static void returnToPlayer(ServerPlayer p,UUID id,ItemStack item){Check.log.add("fallback");}
}
class CertifiedSpellRewardService {
 record Issue(UUID id,ItemStack stack) {}
 static SpellCertificate buildCertificate(SpellCertificationEntity e){return new SpellCertificate(UUID.randomUUID());}
 static ItemStack buildCertifiedStack(Object server,Object cert,Object def){return new ItemStack();}
 RETURN_DRAFT
 static void showReward(SpellCertificationEntity e,ServerPlayer p,UUID id,ItemStack stack){
  if(!id.equals(Check.trial.draftReturnId))Check.log.add("shown");
  else if(Check.fault.equals("abortDisconnect")){
   Check.fault="disconnect";Check.trial.onDisconnect();
  }
 }
 ISSUE_METHOD
}
class SpellCertificationEntity {
 boolean removed;
 SpellCertificationEntity(){}
 SpellCertificationEntity(Object type,ServerLevel level){Check.trial.entity=this;}
 SpellCertificationEntity getAttribute(Object type){return this;}void setBaseValue(int n){}int getMaxHealth(){return 10;}
 void setHealth(int n){}void initializeSpellHealth(int n){}void setGlowingTag(boolean b){}void setPos(Object p){}
 void initCertification(Object... args){if(Check.fault.equals("init"))throw new IllegalStateException();}
 void discard(){if(!removed){removed=true;controller().abortIfUnfinished();}}
 SpellRuntime spellRuntime; void setSpellRuntime(SpellRuntime runtime){spellRuntime=runtime;}
 int activeProjectileCount(){return 1;}
 Controller controller(){return Check.trial;}ServerLevel level(){return controller().author.server;}
 boolean isRemoved(){return removed;} void eraseAllDanmaku(Object o){}void stopFlightGoal(){}void setDisplayCard(ItemStack stack){}
 SpellCertificationEntity getDanmakuHolder(){return this;}void clearSentQueue(){}void beginDanmakuDefeat(){}
}
class Controller {
 void hideBossBar(){}CertificationState state(){return state;}
 void setConsumedDraft(ItemStack item){consumedDraft=item;}void setStartReceipt(PaymentReceipt receipt){startReceipt=receipt;}
 void beginPrepare(){
  state=CertificationState.PREPARE;
  if(Check.fault.equals("prepareFailure"))throw new IllegalStateException();
  if(Check.fault.equals("prepareRemoved"))entity.discard();
 }
 SpellCertificationEntity entity=new SpellCertificationEntity();ServerPlayer author=new ServerPlayer();
 CertificationState state=CertificationState.ACTIVE;CertificationFailReason failReason;
 boolean issuing;int successTicks;ItemStack consumedDraft=new ItemStack();UUID draftReturnId=UUID.randomUUID();
 PaymentReceipt startReceipt=Check.startPayment();
 boolean isActive(){return state==CertificationState.ACTIVE;}ServerPlayer author(){return author;}
 Object definition(){return this;}Object healthPlan(){return this;}void copyDraftArtworkTo(ItemStack stack){}
 Controller quote(){return this;}long issueCostUnits(){return 7;}
 Long issuePayment(){return issueCostUnits();}
 final double refundRatio=Check.refundRatio;
 FAILURE_REFUND
 int restores;boolean combatOwnedByCertification=true;
 void removeDisplayItem(){}void defeatPlayer(){Check.log.add("resource reset");combatOwnedByCertification=false;}
 void restoreCombatState(){if(combatOwnedByCertification)restores++;combatOwnedByCertification=false;}
 void logState(String s){}void syncState(){}
 void postCertificationEvent(){Check.log.add(state.name());}
 UUID authorId=author.id;Controller quote=this,arena=this,healthPlan=this,definition=this;
 boolean timeoutCompletes=true,survivedLastSegment;int elapsedTicks,activeThreatTicks,countdown=1,duration;
 ServerPlayer lastPlayerPos;boolean checkAliveAndConnected(){return true;}boolean contains(Object p){return true;}
 Object resolve(Object id){return this;}int durationTicks(){return duration;}
 boolean atLastSegment(){return true;}boolean requiresFinalTimeout(){return true;}
 void complete(){success(entity);}
 void finish(){cleanup(entity);}
 void tick(){
  if(state==CertificationState.PREPARE)tickPrepare(entity);else if(isActive())tickActive(entity);
  if(isActive() && ++entity.spellRuntime.ticks==duration)onSpellTimeout();
 }
 CONTROLLER_BODY
}
public class Check {
 static double refundRatio=0.5;
 static int refundErrors;static UUID startId=UUID.randomUUID();
 static PaymentReceipt startPayment(){return new PaymentReceipt(startId,new Provider(),SpellCostContext.CERTIFICATION_START,5,"start-token");}
 static boolean starting;static String fault;static Controller trial;static List<String> log=new ArrayList<>();
 static void check(boolean ok,Object msg){if(!ok)throw new AssertionError(msg);}
 static void run(String mode,String... expected){
  fault=mode;log.clear();trial=new Controller();
  if(mode.equals("prepare"))trial.state=CertificationState.PREPARE;
  if(mode.startsWith("abort")||mode.equals("prepare"))trial.abort();else trial.complete();
  trial.abort();trial.complete();
  check(log.equals(List.of(expected)),mode+log);
  check(trial.author.successMessages==(mode.equals("ok")?1:0),mode+" wrong notification");
  check(trial.startReceipt==null && trial.consumedDraft==null,"retained settled inputs");
  check(trial.restores==1,mode+" combat restore skipped or duplicated");
 }
 static void startup(String mode,String... expected){
  starting=true;fault=mode;log.clear();trial=new Controller();trial.state=CertificationState.DEPOSIT_PAID;
  trial.consumedDraft=null;trial.startReceipt=null;
  boolean ok=CertificationService.start();
  check(ok==mode.equals("started"),mode+" startup status");
  check(log.equals(List.of(expected)),mode+log);
  check((CertificationManager.INSTANCE.current==trial)==ok,mode+" leaked controller");
  if(ok){trial.abort();trial.entity.discard();check(log.equals(List.of("take","refund2","draft","ABORTED")),log);}
  starting=false;
 }
 static void interrupt(boolean disconnect,CertificationState state){
  fault="interrupt";log.clear();trial=new Controller();trial.state=state;
  CertificationManager.INSTANCE.current=trial;
  if(disconnect)trial.onDisconnect();else trial.entity.discard();
  trial.abort();trial.finish();trial.onDisconnect();trial.entity.discard();
  check(log.equals(disconnect?List.of("refund2","draft","FAILED"):List.of("refund5","draft","SYSTEM_ERROR")),log);
  check(trial.restores==1 && trial.entity.isRemoved() && CertificationManager.INSTANCE.current==null,"trial cleanup");
  check(trial.consumedDraft==null && trial.startReceipt==null,"retained trial inputs");
 }
 public static void main(String[] args){
  refundRatio=0.29;fault="decimal";trial=new Controller();
  trial.startReceipt=new PaymentReceipt(startId,new Provider(),SpellCostContext.CERTIFICATION_START,100,"start-token");
  trial.abort();check(log.equals(List.of("refund29","draft","ABORTED")),"decimal refund: "+log);
  refundRatio=0.5;
  log.clear();trial=new Controller();trial.onProjectileContact(trial.author);
  check(log.equals(List.of("resource reset","refund2","draft","FAILED")),"defeat erased the refund: "+log);
  for(var state:List.of(CertificationState.PREPARE,CertificationState.ACTIVE)){
   interrupt(true,state);interrupt(false,state);
  }
  for(String mode:List.of("missing","stale"))startup(mode,"refund5");
  for(String mode:List.of("init","busy"))startup(mode,"take","refund5","draft");
  for(String mode:List.of("refused","removed","throwJoin","prepareFailure","prepareRemoved"))
   startup(mode,"take","refund5","draft","SYSTEM_ERROR");
  startup("started","take");
  run("prepare","refund2","draft","ABORTED");run("abort","refund2","draft","ABORTED");
  run("abortDisconnect","refund2","draft","ABORTED");
  run("bundle","refund5","draft","SYSTEM_ERROR");run("payment","refund5","draft","SYSTEM_ERROR");
  run("storage","paid","refund5","draft","SYSTEM_ERROR","refund7");run("ok","paid","saved","shown","SUCCESS");
  run("removeDuringIssue","paid","refund5","draft","SYSTEM_ERROR","refund7");
  startup("busyThrowRefund","take","refund5","draft");
  run("abortThrowRefund","refund2","draft","ABORTED");
  run("storageThrowRefund","paid","refund5","draft","SYSTEM_ERROR","refund7");
  check(refundErrors==4,"refund exceptions must be reported once each");
  fault="ok";
  for(int n:new int[]{1,20,200})for(boolean hit:new boolean[]{false,true}){
   log.clear();trial=new Controller();trial.state=CertificationState.PREPARE;trial.duration=n;
   for(int i=0;i<n;i++)trial.tick();
   check(log.isEmpty() && trial.survivedLastSegment && trial.isActive(),"premature success");
   if(hit)trial.onProjectileContact(trial.author);
   trial.tick();check(trial.entity.spellRuntime.ticks==n,"extra tick after final timeout");
   check(trial.state==(hit?CertificationState.FAILED:CertificationState.SUCCESS),"final contact priority");
  }
  for(var reason:DanmakuProxyEntity.EndReason.values())for(int balance:new int[]{0,2,12}){
   var p=new ServerPlayer();p.cap.bomb=balance;
   var proxy=new DanmakuProxyEntity(SpellCardType.TIMEOUT_SPELL,true,"card");
   YHStgApi.callback=()->SpellContainer.onProxyEnded(p,proxy,reason);
   YHStgApi.callback.run();YHStgApi.callback.run();
   boolean charge=reason!=DanmakuProxyEntity.EndReason.EXTERNAL_ABORT;
   check(p.cap.bomb==(charge?Math.max(0,balance-5):balance)&&p.cap.life==15,reason);
   check(p.cap.isSpellCardUnavailable("card")==charge && !p.cap.isSpellCardUnavailable("other"),reason);
  }
  System.out.println("PASS: startup rollback, disconnect, removal, reentrant abort, refunds, issuance ordering, final-tick hits, survival lock and balances");
 }
}
'''
    for key, value in parts.items():
        java = java.replace(key, re.sub(r'(?:dev\.xkmc\.youkaishomecoming|vibe\.liteming\.gensokyodanmaku)(?:\.[a-z_]+)*\.', '', value))
    java = java.replace('CertificationController registered', 'Controller registered')
    with tempfile.TemporaryDirectory(prefix='spell-settlement-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main(Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1])
