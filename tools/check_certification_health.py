"""Execute production certification HP/init/damage methods using small adapters.

Does not launch Minecraft; runtime transition and controller completion are adapters.
"""
from pathlib import Path
import subprocess
import tempfile
from check_spell_host_routing import method

ROOT = Path(__file__).resolve().parents[1]


def main():
    source = (ROOT / 'src/main/java/vibe/liteming/gensokyodanmaku/content/spell/certification/SpellCertificationEntity.java').read_text('utf-8')
    methods = '\n'.join(method(source, signature) for signature in (
        'private boolean isOwnedByAuthor(DamageSource source)',
        'protected void actuallyHurt(DamageSource source, float amount)',
        'private static boolean isDanmakuDamage(DamageSource source)',
        'public void initializeSpellHealth(int maxHealth)',
        'public float getHealth()', 'public void setHealth(float health)',
        'int spellHealthMaximum()',
    ))
    java = r'''
class Level {boolean isClientSide;}
class Base {
 float vanillaHealth=20,maxHealth=1024;final Level level=new Level();
 Level level(){return level;}float getMaxHealth(){return maxHealth;}
 public float getHealth(){return vanillaHealth;}public void setHealth(float hp){vanillaHealth=Math.max(0,Math.min(hp,maxHealth));}
}
interface IDanmakuEntity {}
class DanmakuDamageTypes {static final Object DANMAKU_TYPE=new Object();}
record Projectile(Object getOwner) implements IDanmakuEntity {}
class CertificationContactGateway {static Object caster(Object owner){return owner;}}
record DamageSource(Object direct,boolean tag,Object getEntity) {
 DamageSource(Object direct,boolean tag){this(direct,tag,CertificationController.AUTHOR);}
 Object getDirectEntity(){return direct;}boolean is(Object type){return tag;}
}
enum CertificationState {PREPARE,ACTIVE}
class CertificationController {
 boolean breakable=true;CertificationState state=CertificationState.ACTIVE;int broken,failed;
 static final Object AUTHOR=new Object();Object author(){return AUTHOR;}
 void onTransitionFailed(){failed++;}
 boolean canBeBroken(){return breakable;}CertificationState state(){return state;}
 void onSpellBroken(){broken++;}
}
class SpellRuntime {
 int hurts,breaks;boolean transition,target;Runnable onBreak=()->{};
 boolean hasSpellBreakTarget(){return target;}
 void hurt(SpellCertificationEntity entity,DamageSource source,float damage){hurts++;}
 boolean triggerSpellHealthBreak(SpellCertificationEntity entity,DamageSource source){breaks++;if(transition)onBreak.run();return transition;}
}
class SpellCertificationEntity extends Base {
 Float spellHealth;int spellHealthMaximum;
 CertificationController controller=new CertificationController();SpellRuntime spellRuntime=new SpellRuntime();
 METHODS
}
public class Check {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  var entity=new SpellCertificationEntity();entity.setHealth(15);
  check(entity.getHealth()==15,"pre-init vanilla health path broken");
  entity.initializeSpellHealth(50000);
  check(entity.getHealth()==50000 && entity.vanillaHealth==1024 && entity.spellHealthMaximum()==50000,"large spell HP clamped to vanilla attribute cap");
  entity.actuallyHurt(new DamageSource(new Object(),false),100);
  check(entity.getHealth()==50000 && entity.spellRuntime.hurts==0,"melee/environment damage broke certification");
  entity.actuallyHurt(new DamageSource(new Projectile(new Object()),true),100);
  entity.actuallyHurt(new DamageSource(null,true,null),100);
  check(entity.getHealth()==50000 && entity.spellRuntime.hurts==0,"foreign or ownerless damage accepted");
  var bullet=new DamageSource(new Projectile(CertificationController.AUTHOR),false);
  entity.actuallyHurt(bullet,12.5f);
  check(entity.getHealth()==49987.5f && entity.spellRuntime.hurts==1,"direct danmaku or fractional HP lost");
  entity.actuallyHurt(new DamageSource(null,true),7.5f);
  check(entity.getHealth()==49980 && entity.spellRuntime.hurts==2,"tagged danmaku fallback rejected");
  entity.spellRuntime.target=true;entity.spellRuntime.transition=true;entity.spellRuntime.onBreak=()->entity.initializeSpellHealth(800);
  entity.actuallyHurt(bullet,100000);
  check(entity.getHealth()==800 && entity.spellHealthMaximum()==800 && entity.controller.broken==0,"first segment ended whole certification");
  check(entity.spellRuntime.breaks==1,"on_break not invoked");
  entity.spellRuntime.transition=false;entity.actuallyHurt(bullet,800);
  check(entity.controller.failed==1 && entity.controller.broken==0,"failed phase change awarded certification");
  entity.spellRuntime.target=false;entity.actuallyHurt(bullet,800);
  check(entity.controller.broken==1 && entity.spellRuntime.breaks==3,"terminal break skipped controller or callback");
  entity.initializeSpellHealth(50);entity.setHealth(Float.NaN);
  check(entity.getHealth()==50,"NaN corrupted certification health");
  entity.controller.state=CertificationState.PREPARE;entity.actuallyHurt(bullet,100);
  check(entity.getHealth()==50,"prepare state took damage");
  entity.controller.state=CertificationState.ACTIVE;entity.controller.breakable=false;entity.actuallyHurt(bullet,100);
  check(entity.getHealth()==50,"survival-only trial became breakable");
  entity.controller.breakable=true;entity.level.isClientSide=true;entity.actuallyHurt(bullet,100);
  check(entity.getHealth()==50,"client applied authoritative damage");
  System.out.println("PASS: certification danmaku-only damage, multi-phase break, large/fractional HP, bounded projection and controller/client guards");
 }
}
'''.replace('METHODS', methods.replace('net.minecraft.world.entity.projectile.Projectile','Projectile'))
    with tempfile.TemporaryDirectory(prefix='gd-certification-health-') as directory:
        path = Path(directory) / 'Check.java'
        path.write_text(java, encoding='utf-8')
        subprocess.run(['javac', '-encoding', 'UTF-8', '-d', directory, str(path)], check=True)
        subprocess.run(['java', '-cp', directory, 'Check'], check=True)


if __name__ == '__main__':
    main()
