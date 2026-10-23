"""Exercise actual optional bridge/catalog/hint code with public-API-shaped adapters.
This verifies reflection/fallback/control flow, not OYSM rendering or its GPU behavior.
"""
from pathlib import Path
import re
import subprocess
import tempfile


def main():
    root = Path(__file__).resolve().parents[1] / 'src/main/java/vibe/liteming/gensokyodanmaku/compat/ysm'
    sources = []
    aliases = {'rip.ysm.api.client.ExternalModelRenderAPI': 'ModelAPI',
               'rip.ysm.api.entity.EntityModelBindingAPI': 'BindingAPI',
               'rip.ysm.api.ModelReference': 'ModelReference',
               'rip.ysm.api.client.EntityPresentationClientAPI$Presentation': 'Presentation',
               'rip.ysm.api.client.EntityPresentationClientAPI': 'PresentationAPI'}
    for name in ['YSMClientCompat', 'YsmModelCatalogBridge', 'YsmAnimationHints', 'YsmSpellHintState']:
        text = (root / (name + '.java')).read_text(encoding='utf-8')
        text = re.sub(r'(?m)^(?:package|import) .+;\s*', '', text)
        text = text.replace('public final class ', 'final class ').replace('public record YsmSpellHintState', 'record YsmSpellHintState')
        text = text.replace('vibe.liteming.gensokyodanmaku.init.data.YHModConfig', 'YHModConfig')
        for old, new in aliases.items():
            text = text.replace('"' + old + '"', '"CheckYsmSpellCompat$' + new + '"')
        text = text.replace('Class.forName("CheckYsmSpellCompat$ModelAPI")',
                            'Class.forName(System.getProperty("model.api", "CheckYsmSpellCompat$ModelAPI"))')
        sources.append(text)
    java = r"""
import java.util.*;import java.util.function.*;import java.lang.reflect.*;
@interface Nullable {} @interface OnlyIn {Dist value();}enum Dist {CLIENT}
@interface EventBusSubscriber {String modid();Dist value();} @interface SubscribeEvent {}
class GensokyoDanmaku {static final String MODID="gensokyo_danmaku";}
class RenderFrameEvent {static class Pre {}}
class PoseStack {}interface MultiBufferSource {}class EntityRenderer<T> {}
class ShooterRenderer<T> extends EntityRenderer<T> {}
class Entity {}
class LivingEntity extends Entity {
 boolean beaten,ground=true,gravity;int phase;Vec motion=new Vec();float getXRot(){return 20;}
 boolean hasEffect(Object effect){return beaten;}boolean isNoGravity(){return gravity;}
 boolean onGround(){return ground;}Vec getDeltaMovement(){return motion;}
}
class Vec {double speed;double horizontalDistanceSqr(){return speed;}}
class Player extends LivingEntity {}
class BeatenMobState {
 static final int NONE=0,DEFEAT=1,FALLING=2,PRONE=3;
 static int phase(LivingEntity entity){return entity.phase;}
}
class CompoundTag {Map<String,String> data=new HashMap<>();String getString(String k){return data.getOrDefault(k,"");}}
class YHEffects {static final Effect BEATEN=new Effect();static class Effect {Object holder(){return this;}}}
class YHModConfig {static final Config COMMON=new Config();static class Config {Value modelPresentationWalkSpeed=new Value();}static class Value {double get(){return .05;}}}
interface YsmRenderOverrideTarget {String getYsmModelOverride();String getYsmTextureOverride();}
class Host extends LivingEntity implements YsmRenderOverrideTarget {
 String model="",texture="";public String getYsmModelOverride(){return model;}public String getYsmTextureOverride(){return texture;}
}
class YsmSpellHintClient {static String hint="";static String animationOverride(LivingEntity e){return hint;}}
PRODUCTION
public class CheckYsmSpellCompat {
 public static class ModelReference {public String path(){return "pack/main";}}
 public static class ModelAPI {
  static boolean fail,reenter;static String model,texture,hint;static int calls;
  public static boolean render(Entity e,String m,String t,String h,float y,float p,float tick,PoseStack pose,MultiBufferSource buffer,int light){
   calls++;model=m;texture=t;hint=h;
   if(reenter)check(!YSMClientCompat.delegateRender((LivingEntity)e,y,tick,pose,buffer,light),"delegation reentered");
   if(fail)throw new IllegalStateException();return true;
  }
  public static Optional<ModelReference> resolve(String model){return model.equals("missing")?Optional.empty():Optional.of(new ModelReference());}
  public static List<String> getLoadedModelReferences(){return List.of("pack/main","other/main");}
  public static List<String> getModelTextureNames(String m){return List.of("default","alternate");}
  public static List<String> getModelAnimationNames(String m){return List.of("cast","idle");}
 }
 public static class BindingAPI {
  public static CompoundTag effective(Entity e){var tag=new CompoundTag();tag.data.put("model","bound/main");tag.data.put("texture","bound");return tag;}
 }
 public record Presentation(String hint,String clip,String replayKey,Map<String,Float> parameters,boolean lockAnimation){}
 public static class PresentationAPI {
  static Predicate<EntityRenderer<?>> host;static BiFunction<Entity,String,Object> provider;
  public static void registerHostRenderer(String owner,Predicate<EntityRenderer<?>> p){host=p;}
  public static void registerProvider(String owner,BiFunction<Entity,String,Object> p){provider=p;}
 }
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[]args){
  var host=new Host();var pose=new PoseStack();MultiBufferSource buffer=new MultiBufferSource(){};
  if(args.length>0){check(!YSMClientCompat.isLoaded(),"missing API loaded");
   check(YSMClientCompat.loadedModelIds().isEmpty(),"missing API catalog");
   check(!YSMClientCompat.delegateRender(host,0,0,pose,buffer,15),"missing API render");
   System.out.println("PASS: optional OYSM absence");return;}
  check(YSMClientCompat.isLoaded(),"API probe failed");YSMClientCompat.register();
  check(PresentationAPI.host.test(new ShooterRenderer<>()),"shooter host not claimed");
  check(!PresentationAPI.host.test(new EntityRenderer<>()),"unrelated renderer claimed");
  check(PresentationAPI.provider.apply(new LivingEntity(),"pack/main")==null,"unrelated entity presentation overridden");
  check(YsmModelCatalogBridge.modelIds().equals(List.of("other/main","pack/main")),"catalog empty/unsorted");
  check(YsmModelCatalogBridge.getAvailableTextures("pack/main").size()==2,"textures missing");
  check(YsmModelCatalogBridge.getAvailableAnimations("pack/main").contains("cast"),"animations missing");
  check(YsmModelCatalogBridge.modelReference("pack").equals("pack/main"),"canonical reference lost");
  check(YsmModelCatalogBridge.modelReference("missing").equals("missing"),"missing model fallback");
  check(YsmModelCatalogBridge.parent("folder/pack/main").equals("folder/pack"),"folder grouping");
  check(YsmModelCatalogBridge.animationGroup("spell.cast_2").equals("spell/cast"),"animation grouping");
  host.model="authored/main";host.texture="alternate";YsmSpellHintClient.hint="dance";ModelAPI.reenter=true;
  check(YSMClientCompat.delegateRender(host,3,.5f,pose,buffer,15),"delegated render failed");
  check(ModelAPI.model.equals("authored/main")&&ModelAPI.texture.equals("alternate"),"authored override lost");
  check(ModelAPI.hint.equals("calm special=dance"),"native animation token grammar lost");
  check(!YSMClientCompat.isDelegatingRender(),"depth leaked after render");
  ModelAPI.fail=true;check(!YSMClientCompat.delegateRender(host,0,0,pose,buffer,15),"failed API did not fall back");
  check(!YSMClientCompat.isDelegatingRender(),"depth leaked after exception");ModelAPI.fail=false;
  host.model="";host.texture="";check(YSMClientCompat.delegateRender(host,0,0,pose,buffer,15),"bound model rejected");
  check(ModelAPI.model.equals("bound/main")&&ModelAPI.texture.equals("bound"),"binding fallback lost");
  host.beaten=true;YsmSpellHintClient.hint="";
  check(YSMClientCompat.animationHint(host).isEmpty(),"client inferred prone before server phase arrived");
  for(int phase=1;phase<=3;phase++){
   host.phase=phase;var projected=(Presentation)PresentationAPI.provider.apply(host,"pack/main");
   String name=switch(phase){case 1->"beaten_defeat";case 2->"beaten_falling";default->"beaten_prone";};
   check(projected.lockAnimation()&&projected.hint().startsWith("special="+name),"server phase projection missing: "+phase);
  }
  var player=new Player();player.beaten=true;
  check(YSMClientCompat.animationHint(player).startsWith("special=beaten_prone"),"mob phases changed player hint");
  var state=YsmSpellHintState.create("cast",100,20,1);
  check(state.active(119)&&!state.active(120),"hint expiry boundary");
  check(YsmSpellHintState.create("cast",Long.MAX_VALUE-1,20,1).expiresAt()==Long.MAX_VALUE,"expiry overflow");
  System.out.println("PASS: optional API reflection, model catalog, delegation, token grammar, expiry and fallback");
 }
}
""".replace('PRODUCTION', '\n'.join(sources))
    with tempfile.TemporaryDirectory(prefix='gd-ysm-') as directory:
        path = Path(directory) / 'CheckYsmSpellCompat.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'CheckYsmSpellCompat'], check=True)
        subprocess.run(['java', '-Dmodel.api=absent.ModelAPI', '-cp', directory, 'CheckYsmSpellCompat', 'missing'], check=True)


if __name__ == '__main__':
    main()
