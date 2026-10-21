"""Execute GD's actual holder factories and callback forwarding with entity/API adapters.
No Minecraft world, Mixin transformation, damage engine or renderer is launched.
"""
from pathlib import Path
import re
import subprocess
import tempfile
import sys

sys.dont_write_bytecode = True
from check_player_clone_lifecycle import method


def main():
    root = Path(__file__).resolve().parents[1] / 'src/main/java/vibe/liteming/gensokyodanmaku'
    sources=[]
    replacements={
        'vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity':'RuntimeDanmakuBulletEntity',
        'vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity':'RuntimeDanmakuLaserEntity',
        'vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity':'TextDanmakuEntity',
        'dev.xkmc.danmakuapi.init.registrate.DanmakuItems':'DanmakuItems',
        'vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity':'ShooterEntity',
        'vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterData':'ShooterData',
        'vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities':'GDMEntities',
        'dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard':'SpellCard',
        'dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile':'SimplifiedProjectile',
        'dev.xkmc.danmakuapi.content.entity.ItemBulletEntity':'ItemBulletEntity',
        'vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper':'GrazeHelper',
        'net.minecraft.world.entity.player.Player':'Player',
    }
    for name in ['content/spell/spellcard/LivingCardHolder.java','content/spell/item/PlayerHolder.java','content/spell/action/TrailCardHolder.java']:
        text=(root/name).read_text(encoding='utf-8')
        text=re.sub(r'(?m)^(?:package|import) .+;\s*','',text)
        text=text.replace('public interface LivingCardHolder','interface LivingCardHolder').replace('public record PlayerHolder','record PlayerHolder').replace('public class TrailCardHolder','class TrailCardHolder')
        for old,new in replacements.items():text=text.replace(old,new)
        sources.append(text)
    shooter_source = (root / 'content/spell/shooter/ShooterEntity.java').read_text('utf-8')
    shooter_methods = '\n'.join(method(shooter_source, signature) for signature in (
        'public LivingEntity shooter()',
        'public ShooterEntity prepareShooter(ShooterData data, SpellCard spell)',
    ))
    java=r"""
import java.util.*;
@interface Nullable {}
class Vec3 {double x,y,z;Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
 Vec3 add(double x,double y,double z){return new Vec3(this.x+x,this.y+y,this.z+z);}Vec3 subtract(Vec3 v){return new Vec3(x-v.x,y-v.y,z-v.z);}
 Vec3 subtract(double x,double y,double z){return new Vec3(this.x-x,this.y-y,this.z-z);}double lengthSqr(){return x*x+y*y+z*z;}
 Vec3 normalize(){double l=Math.sqrt(lengthSqr());return new Vec3(x/l,y/l,z/l);}}
class RandomSource {}class Level {List<Entity> spawned=new ArrayList<>();void addFreshEntity(Entity e){spawned.add(e);}}
class Entity {Level level;boolean removed;Entity(Level l){level=l;}Level level(){return level;}boolean isRemoved(){return removed;}}
class LivingEntity extends Entity {
 LivingEntity(Level l){super(l);}Vec3 position(){return new Vec3(0,0,0);}float getBbHeight(){return 2;}RandomSource getRandom(){return new RandomSource();}Vec3 getForward(){return new Vec3(0,0,1);}Vec3 getDeltaMovement(){return new Vec3(1,0,0);}
}
class Player extends LivingEntity {Player(Level l){super(l);}}
class DamageSource {}interface IDanmakuEntity {}class DanmakuDamageTypes {static DamageSource danmaku(Object e){return new DamageSource();}}
class ItemStack {}enum DyeColor {WHITE}
interface DanmakuBullet {float damage();Entry get(DyeColor c);}
interface DanmakuLaser {float damage();int setupLength();Entry get(DyeColor c);}
class Entry {ItemStack asStack(){return new ItemStack();}}
class SimplifiedProjectile extends Entity {SimplifiedProjectile(Level l){super(l);}}
class TrailAction {CardHolder holder;void setup(CardHolder h){holder=h;}}
class ItemBulletEntity extends SimplifiedProjectile {
 LivingEntity owner;float damage;int life;boolean blockIgnored,entityIgnored;TrailAction afterExpiry;
 ItemBulletEntity(Level l){super(l);}void setPos(Vec3 v){}void setItem(ItemStack s){}
 void setup(float d,int n,boolean a,boolean b,Vec3 v){damage=d;life=n;blockIgnored=a;entityIgnored=b;}
}
class ItemLaserEntity extends SimplifiedProjectile {
 LivingEntity owner;float damage;int life,setupLength;boolean entityIgnored;
 ItemLaserEntity(Level l){super(l);}float getBbHeight(){return 2;}void setPos(Vec3 v){}void setItem(ItemStack s){}
 void setup(float d,int n,float len,boolean ignored,Vec3 v){damage=d;life=n;entityIgnored=ignored;}
}
class RuntimeDanmakuBulletEntity extends ItemBulletEntity {
 LivingEntity target;RuntimeDanmakuBulletEntity(Object type,LivingEntity owner,Level l){super(l);this.owner=owner;}
 boolean captured;void captureHarmfulPlayerSnapshot(LivingEntity s,LivingEntity t){captured=true;} boolean restricted;void restrictPlayerSpellDamage(LivingEntity e){restricted=true;}
 void setRetargetTarget(LivingEntity e){target=e;}
}
class RuntimeDanmakuLaserEntity extends ItemLaserEntity {boolean captured;void captureHarmfulPlayerSnapshot(LivingEntity s,LivingEntity t){captured=true;} boolean restricted;void restrictPlayerSpellDamage(LivingEntity e){restricted=true;} RuntimeDanmakuLaserEntity(Object type,LivingEntity owner,Level l){super(l);this.owner=owner;}}
class TextDanmakuEntity extends RuntimeDanmakuLaserEntity {
 float length;String text;int color;Vec3 position;
 TextDanmakuEntity(Object type,LivingEntity owner,Level l){super(type,owner,l);}
 void configureText(String text,float size,int color){this.text=text;this.color=color;length=text.length()*size;}
 @Override void setPos(Vec3 pos){position=pos;}
}
class DanmakuItems {enum Laser implements DanmakuLaser {PENCIL;
 public float damage(){return 13;}public int setupLength(){return 3;}public Entry get(DyeColor c){return new Entry();}}}
class ShooterData {}class SpellCard {}
class ShooterEntity extends LivingEntity implements LivingCardHolder {
 LivingEntity owner,target;ShooterEntity(Object type,Level l){super(l);}void setup(LivingEntity o,LivingEntity t,ShooterData d,SpellCard s){owner=o;target=t;}
 Object nonSpellHost;
 LivingEntity getOwner(){return owner;}
 public LivingEntity self(){return this;}
 public LivingEntity targetEntity(){return target;}
 SHOOTER_METHODS
}
class GDMEntities {static final EntryType RUNTIME_DANMAKU=new EntryType(),RUNTIME_LASER=new EntryType(),TEXT_DANMAKU=new EntryType(),SHOOTER=new EntryType();static class EntryType{Object get(){return this;}}}
interface CardHolder {
 LivingEntity self();Vec3 center();Vec3 forward();Vec3 target();Vec3 targetVelocity();RandomSource random();void shoot(SimplifiedProjectile p);
 ItemBulletEntity prepareDanmaku(int n,Vec3 v,DanmakuBullet t,DyeColor c);ItemLaserEntity prepareLaser(int n,Vec3 p,Vec3 v,float len,DanmakuLaser t,DyeColor c);
 default DamageSource getDanmakuDamageSource(IDanmakuEntity d){return new DamageSource();}
}
interface ItemSpellCacheAccessor {List<SimplifiedProjectile> gensokyoDanmaku$getCache();}
class ItemSpell implements ItemSpellCacheAccessor {
 Vec3 dir=new Vec3(0,0,1),targetPos;List<SimplifiedProjectile> cache=new ArrayList<>();public List<SimplifiedProjectile> gensokyoDanmaku$getCache(){return cache;}
}
class GrazeHelper {static double getEffectivePowerLevel(Player p){return 3;}}
PRODUCTION
public class CheckPlayerSpellHolder {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[]args){
  var world=new Level();var player=new Player(world);var target=new LivingEntity(world);var spell=new ItemSpell();
  var holder=new PlayerHolder(player,spell.dir,spell,target);
  DanmakuBullet bulletType=new DanmakuBullet(){public float damage(){return 7;}public Entry get(DyeColor c){return new Entry();}};
  DanmakuLaser laserType=new DanmakuLaser(){public float damage(){return 11;}public int setupLength(){return 8;}public Entry get(DyeColor c){return new Entry();}};
  var velocity=new Vec3(1,0,0);var bullet=holder.prepareDanmaku(60,velocity,bulletType,DyeColor.WHITE);
  check(bullet instanceof RuntimeDanmakuBulletEntity,"player bypasses GD bullet runtime");
  check(bullet.damage==7&&bullet.blockIgnored&&bullet.entityIgnored,"player damage/collision defaults lost");
  check(((RuntimeDanmakuBulletEntity)bullet).target==target,"retarget context missing");
  check(((RuntimeDanmakuBulletEntity)bullet).restricted&&((RuntimeDanmakuBulletEntity)bullet).captured,"player bullet missing spell identity");
  var laser=holder.prepareLaser(80,velocity,velocity,4,laserType,DyeColor.WHITE);
  check(laser instanceof RuntimeDanmakuLaserEntity&&laser.damage==11&&laser.entityIgnored&&laser.setupLength==8,"player bypasses laser runtime/damage");
  check(((RuntimeDanmakuLaserEntity)laser).restricted&&((RuntimeDanmakuLaserEntity)laser).captured,"player laser missing spell identity");
  bullet.afterExpiry=new TrailAction();holder.shoot(bullet);holder.shoot(laser);
  check(spell.cache.size()==2&&world.spawned.size()==2,"player spell cache/spawn missing");
  check(bullet.afterExpiry.holder==holder,"callback context replaced with API holder");
  var trail=new TrailCardHolder(holder,velocity,velocity);
  check(trail.shooter()==player&&trail.targetEntity()==target&&trail.casterPower()==3,"trail lost caster/target/power");
  check(trail.getDamage(bulletType)==7&&trail.getDamage(laserType)==11,"trail lost typed damage");
  var shooter=trail.prepareShooter(new ShooterData(),new SpellCard());
  check(shooter!=null&&shooter.owner==player&&shooter.target==target,"trail shooter is null/wrong owner");
  trail.shoot(shooter);check(world.spawned.contains(shooter),"trail shooter never spawned");
  var host = new Object();shooter.nonSpellHost = host;
  var child = shooter.prepareShooter(new ShooterData(),new SpellCard());
  var grandchild = child.prepareShooter(new ShooterData(),new SpellCard());
  check(child.owner==player&&grandchild.owner==player,"nested shooter replaced original caster with emitter");
  check(child.target==target&&grandchild.target==target,"nested shooter lost target");
  check(child.nonSpellHost==host&&grandchild.nonSpellHost==host,"nested shooter lost nonspell host");
  var childBullet=(RuntimeDanmakuBulletEntity)grandchild.prepareDanmaku(60,velocity,bulletType,DyeColor.WHITE);
  var childLaser=(RuntimeDanmakuLaserEntity)grandchild.prepareLaser(60,velocity,velocity,4,laserType,DyeColor.WHITE);
  check(childBullet.owner==player&&childBullet.restricted&&childBullet.captured,"nested bullet lost player targeting identity");
  check(childLaser.owner==player&&childLaser.restricted&&childLaser.captured,"nested laser lost player targeting identity");
  check(trail.prepareDanmaku(30,velocity,bulletType,DyeColor.WHITE) instanceof RuntimeDanmakuBulletEntity,"trail drops runtime factories");
  var text=trail.prepareTextDanmaku(40,velocity,velocity,.4f,"ABC",0xff123456);
  check(text.restricted,"player text missing spell identity");
  check(text.owner==player&&text.damage==13&&text.life==40&&text.setupLength==3,"text owner/typed damage/setup missing");
  check(text.text.equals("ABC")&&text.color==0xff123456&&text.position.y==-1,"text factory lost content/beam anchor");
  trail.shoot(text);check(spell.cache.contains(text)&&world.spawned.contains(text),"text bypassed player cache/spawn");
  System.out.println("PASS: player/trail runtime factories, damage, callback holder, targets, cache and shooter forwarding");
 }
}
""".replace('PRODUCTION','\n'.join(sources)).replace('SHOOTER_METHODS', shooter_methods)
    with tempfile.TemporaryDirectory(prefix='gd-player-holder-') as directory:
        path=Path(directory)/'CheckPlayerSpellHolder.java';path.write_text(java,encoding='utf-8')
        subprocess.run(['javac','-encoding','UTF-8',str(path)],check=True)
        subprocess.run(['java','-cp',directory,'CheckPlayerSpellHolder'],check=True)


if __name__=='__main__':main()
