"""Execute the production certificate validator with isolated storage/policy adapters.
Does not prove actual Minecraft components, disk codecs, or live network behavior.
"""
from pathlib import Path
import re
import subprocess
import tempfile


def main():
    root = Path(__file__).resolve().parents[1]
    source = (root / 'src/main/java/vibe/liteming/gensokyodanmaku/content/spell/certification/CertifiedSpellValidator.java').read_text(encoding='utf-8')
    source = re.sub(r'(?m)^(?:package|import) .+;\s*', '', source)
    source = source.replace('public final class CertifiedSpellValidator', 'final class CertifiedSpellValidator')
    source = source.replace('vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCapability', 'SpellCapability')
    java = r"""
import java.util.*;
import java.util.function.Consumer;
@interface Nullable {}
class CompoundTag extends HashMap<String,Object> {
 boolean contains(String k){return containsKey(k);}String getString(String k){return (String)getOrDefault(k,"");}
 int getInt(String k){return ((Number)getOrDefault(k,0)).intValue();}long getLong(String k){return ((Number)getOrDefault(k,0L)).longValue();}
 void putString(String k,String v){put(k,v);}void putInt(String k,int v){put(k,v);}void putLong(String k,long v){put(k,v);}
}
class ItemStack {CompoundTag tag=new CompoundTag();boolean isEmpty(){return false;}}
class DynamicSpellItem {
 static CompoundTag getTag(ItemStack s){return s.tag;}
 static void updateTag(ItemStack s,Consumer<CompoundTag> c){c.accept(s.tag);}
}
class ServerPlayer {Object server=new Object();boolean op;boolean hasPermissions(int n){return op;}}
class SpellDefinition {String name;SpellDefinition(String n){name=n;}}
class SpellHealthPlan {
 SpellDefinition def;int duration=300,health=10;Map<String,SpellDefinition> definitions;
 SpellHealthPlan(SpellDefinition d){def=d;definitions=Map.of("root",d);}
 SpellDefinition rootDefinition(){return def;}Map<String,SpellDefinition> definitions(){return definitions;}
 int totalDurationTicks(){return duration;}int totalHealth(){return health;}
 static SpellHealthPlan analyzeLegacyBundle(SpellDefinition d,java.util.function.Function<String,SpellDefinition> f){return new SpellHealthPlan(d);}
}
enum SpellCapability {COMMAND}
enum SpellCapabilityPolicy {OP_ONLY, ALLOWED}
class SpellCapabilityPolicies {
 static SpellCapabilityPolicy policy=SpellCapabilityPolicy.ALLOWED;
 static SpellCapabilityPolicy currentPolicy(SpellCapability c){return policy;}
 static Set<SpellCapability> experimentalCapabilities(){return Set.of();}
}
class SpellAnalysisLimits {
 static SpellAnalysisLimits certification(){return new SpellAnalysisLimits();}
 int certificationWindowTicks(){return 1200;}SpellAnalysisLimits withCertificationWindow(int n){return this;}
}
enum SpellAnalysisProfile {CERTIFICATION}
record Analysis(Set<SpellCapability> requiredCapabilities){}
class SpellAnalyzer {
 static boolean rejected;
 static Analysis analyzeOperatorTest(SpellDefinition d,SpellAnalysisLimits l){return new Analysis(Set.of(SpellCapability.COMMAND));}
 static void analyze(Object...args){if(rejected)throw new IllegalArgumentException();}
}
class SpecialNodeCounter {static int count(SpellDefinition d){return 0;}}
class SpellHash {
 static String actual="a".repeat(64);
 static String canonicalHash(SpellDefinition d){return actual;}
 static String canonicalBundleHash(Object defs){return actual;}
}
record SpellCertificate(UUID certificateId,String definitionHash,int certifiedDuration,long costUnits,
        int healthPlanVersion,boolean operatorTest,Set<SpellCapability> capabilities,Object draftBudget,
        int certificationRulesVersion,int specialNodeQuota) {static final int BUNDLE_VERSION=1,CURRENT_HEALTH_PLAN_VERSION=2,CURRENT_RULES_VERSION=2;}
class CertifiedSpellStorage {
 static SpellCertificate cert;static SpellHealthPlan plan;static int loads;
 static SpellCertificate loadCertificate(Object server,String hash,String id){loads++;return cert;}
 static SpellHealthPlan loadHealthPlan(Object server,SpellCertificate cert){return plan;}
 static SpellDefinition loadDefinition(Object server,String hash){return plan.def;}
}
class CertificationService {
 static boolean rejectBudget;
 static int rewardDurationTicks(int n){return n*2;}
 static void validateCertifiedPlan(SpellHealthPlan p,Object b){if(rejectBudget)throw new IllegalArgumentException();}
}
PRODUCTION
public class CheckCertifiedValidation {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static ItemStack stack;static ServerPlayer player=new ServerPlayer();
 static SpellCertificate certificate(boolean operator,int version){return new SpellCertificate(
   UUID.fromString("00000000-0000-0000-0000-000000000001"),"a".repeat(64),300,12L,version,operator,Set.of(),new Object(),2,0);}
 static void reset(){
  stack=new ItemStack();CertifiedSpellStorage.cert=certificate(false,1);
  CertifiedSpellStorage.plan=new SpellHealthPlan(new SpellDefinition("frozen"));
  CertifiedSpellValidator.tagCertified(stack,CertifiedSpellStorage.cert);
  SpellHash.actual="a".repeat(64);player.op=false;CertificationService.rejectBudget=false;
  SpellCapabilityPolicies.policy=SpellCapabilityPolicy.ALLOWED;
 }
 static boolean valid(){return CertifiedSpellValidator.resolveCertifiedPlan(player,stack)!=null;}
 public static void main(String[] args){
  reset();check(valid(),"valid v1 frozen bundle rejected");
  CertifiedSpellStorage.cert=certificate(false,2);check(valid(),"valid v2 rejected");
  CertifiedSpellStorage.cert=certificate(false,3);check(!valid(),"unknown plan accepted");reset();
  check(CertifiedSpellValidator.resolveCertifiedDefinition(player,stack)==CertifiedSpellStorage.plan.def,"did not use immutable storage");
  check(CertifiedSpellValidator.getCertifiedCastDuration(stack)==600,"reward-duration multiplier lost");
  for(String field:List.of("certificate_id","certified_duration","certified_cost")){
   reset();stack.tag.put(field,field.equals("certificate_id")?"forged":field.equals("certified_cost")?13L:301);
   check(!valid(),"accepted tampered "+field);
  }
  reset();SpellHash.actual="b".repeat(64);check(!valid(),"accepted changed bundle hash");
  reset();CertifiedSpellStorage.plan.duration=301;check(!valid(),"accepted mismatched duration");
  reset();CertifiedSpellStorage.plan.health=0;check(!valid(),"accepted zero health");
  reset();CertificationService.rejectBudget=true;check(!valid(),"ignored draft budget policy");
  reset();CertifiedSpellStorage.cert=null;check(!valid(),"missing certificate accepted");
  reset();CertifiedSpellStorage.plan=null;check(!valid(),"missing health plan accepted");
  reset();CertifiedSpellStorage.cert=certificate(true,1);SpellCapabilityPolicies.policy=SpellCapabilityPolicy.OP_ONLY;
  check(!valid(),"operator test item grants operator capability");player.op=true;check(valid(),"operator test rejects operator");
  reset();int before=CertifiedSpellStorage.loads;stack.tag.putString("certified_hash","../../outside");
  check(!valid()&&CertifiedSpellStorage.loads==before,"untrusted hash reaches filesystem");
  reset();CertifiedSpellStorage.cert=certificate(false,0);
  check(CertifiedSpellValidator.resolveCertifiedDefinition(player,stack)!=null,"legacy certificate rejected");
  SpellHash.actual="b".repeat(64);check(CertifiedSpellValidator.resolveCertifiedDefinition(player,stack)==null,"legacy hash bypass");
  System.out.println("PASS: immutable certificate, tampering, budget, operator and legacy validation");
 }
}
""".replace('PRODUCTION', source)
    with tempfile.TemporaryDirectory(prefix='gd-certificate-') as directory:
        path = Path(directory) / 'CheckCertifiedValidation.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'CheckCertifiedValidation'], check=True)


if __name__ == '__main__':
    main()
