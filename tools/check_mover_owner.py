"""Execute migrated mover owner resolution with Minecraft adapters (no live game)."""
import tempfile, subprocess
from pathlib import Path
from check_runtime_laser import SOURCES, PREFIX
sources=dict(SOURCES)
sources.pop("CheckLaser.java")
k="dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.java"
sources[k]=sources[k].replace("public net.minecraft.world.phys.Vec3 rot()", "public net.minecraft.world.entity.Entity getOwner(){return null;}public net.minecraft.world.phys.Vec3 rot()")
sources["net/minecraft/world/entity/TraceableEntity.java"]="package net.minecraft.world.entity;public interface TraceableEntity{Entity getOwner();}"
sources["dev/xkmc/danmakuapi/api/IDanmakuEntity.java"]="package dev.xkmc.danmakuapi.api;public interface IDanmakuEntity{dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile self();net.minecraft.world.entity.TraceableEntity asTraceable();}"
k="dev/xkmc/danmakuapi/content/entity/ItemLaserEntity.java"
sources[k]=sources[k].replace("public int life=100;", "public net.minecraft.world.entity.TraceableEntity asTraceable(){return null;}public int life=100;")
sources["dev/xkmc/danmakuapi/content/spell/spellcard/CardHolder.java"]="package dev.xkmc.danmakuapi.content.spell.spellcard;public interface CardHolder{net.minecraft.world.phys.Vec3 center();net.minecraft.world.phys.Vec3 forward();}"
sources["dev/xkmc/danmakuapi/content/entity/DanmakuHelper.java"]="""package dev.xkmc.danmakuapi.content.entity;import net.minecraft.world.phys.Vec3;public class DanmakuHelper{public static Orientation getOrientation(Vec3 d){return new Orientation(d);}public record Orientation(Vec3 forward){public Vec3 side(){return new Vec3(1,0,0);}public Vec3 normal(){return new Vec3(0,1,0);}}}"""
k="net/minecraft/world/phys/Vec3.java"
sources[k]=sources[k].replace("public double lengthSqr()", "public double length(){return Math.sqrt(lengthSqr());}public Vec3 normalize(){return scale(1/length());}public double lengthSqr()")
sources["org/jetbrains/annotations/Nullable.java"]="package org.jetbrains.annotations;public @interface Nullable{}"
sources["net/minecraft/server/level/ServerLevel.java"]="package net.minecraft.server.level;public class ServerLevel extends net.minecraft.world.level.Level{public net.minecraft.world.entity.Entity getEntity(java.util.UUID id){return null;}}"
k="net/minecraft/world/level/Level.java"
sources[k]=sources[k].replace("public boolean isClientSide()", "public net.minecraft.world.entity.Entity getEntity(int id){return null;}public boolean isClientSide()")
k="net/minecraft/world/entity/Entity.java"
sources[k]=sources[k].replace("public double xOld", "public int getId(){return 1;}public java.util.UUID getUUID(){return new java.util.UUID(0,1);}public boolean isAlive(){return true;}public boolean isRemoved(){return false;}public double xOld")
sources[k]=sources[k].replace("public net.minecraft.world.level.Level level(){return new net.minecraft.world.level.Level();}","public static final net.minecraft.world.level.Level WORLD=new net.minecraft.world.level.Level();public net.minecraft.world.level.Level level(){return WORLD;}")
k="net/minecraft/world/phys/Vec3.java"
sources[k]=sources[k].replace("public double length(){", "public double dot(Vec3 v){return x*v.x+y*v.y+z*v.z;}public Vec3 cross(Vec3 v){return new Vec3(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x);}public double length(){")
# Simulate only the redirect call site; invoke the real production mixin handler.
# This checks calculations and nested dispatch, not live Mixin transformation.
sources["org/spongepowered/asm/mixin/Mixin.java"]="package org.spongepowered.asm.mixin;public @interface Mixin{Class<?>[] value();boolean remap() default true;}"
sources["org/spongepowered/asm/mixin/injection/At.java"]="package org.spongepowered.asm.mixin.injection;public @interface At{String value();String target();boolean remap() default true;}"
sources["org/spongepowered/asm/mixin/injection/Redirect.java"]="package org.spongepowered.asm.mixin.injection;public @interface Redirect{String method();At at();boolean remap() default true;}"
k="dev/xkmc/danmakuapi/content/spell/mover/TargetPosMover.java"
sources[k]=sources[k].replace("info.self().self().rot()", "gdcheck.RotationRedirect.apply(info)")
sources["gdcheck/RotationRedirect.java"]="""package gdcheck;
import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;import net.minecraft.world.phys.Vec3;
public class RotationRedirect extends vibe.liteming.gensokyodanmaku.mixin.TargetPosMoverMixin{
public static Vec3 apply(MoverInfo info){try{var m=vibe.liteming.gensokyodanmaku.mixin.TargetPosMoverMixin.class.getDeclaredMethod("gd$stationaryRotation",dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile.class,MoverInfo.class);m.setAccessible(true);return (Vec3)m.invoke(new RotationRedirect(),info.self().self(),info);}catch(Exception e){throw new RuntimeException(e);}}}
"""
sources["CheckOwner.java"]="""import net.minecraft.world.phys.Vec3;import net.minecraft.world.entity.*;import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;import vibe.liteming.gensokyodanmaku.content.spell.mover.*;
public class CheckOwner{
static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
static class Shooter extends LivingEntity implements TraceableEntity{Entity owner;public Entity getOwner(){return owner;}}
static class Holder extends LivingEntity implements dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder{public Vec3 center(){return new Vec3(4,8,12);}public Vec3 forward(){return new Vec3(1,0,0);}}
public static void main(String[] args){
var shooter=new Shooter();shooter.setYRot(42);shooter.setPos(new Vec3(1,2,3));
var adapter=new dev.xkmc.danmakuapi.api.IDanmakuEntity(){public dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile self(){return null;}public TraceableEntity asTraceable(){return shooter;}};
var info=new MoverInfo(1,shooter.position(),Vec3.ZERO,adapter);
check(MoverOwner.entity(info)==shooter,"living shooter context lost");
var locked=new AttachedMover();
check(locked.move(info).vec().equals(Vec3.ZERO),"ownerless attached mover moved");
check(Math.abs(Math.toDegrees(locked.move(info).rot().y)-42)<0.001,"attached mover lost shooter rotation");
var attached=new AttachedFreeRotMover();var free=attached.move(info);
check(Math.abs(Math.toDegrees(free.rot().y)-42)<0.001,"ownerless shooter rotation lost");
check(free.vec().equals(Vec3.ZERO),"ownerless shooter moved");
var stationary=new dev.xkmc.danmakuapi.content.spell.mover.RectMover(shooter.position(),Vec3.ZERO,Vec3.ZERO);
check(Math.abs(Math.toDegrees(stationary.move(info).rot().y)-42)<0.001,"stationary API mover lost shooter rotation");
var start=shooter.position();
var composite=new vibe.liteming.gensokyodanmaku.content.spell.mover.CompositeMover();
composite.add(10,new dev.xkmc.danmakuapi.content.spell.mover.RectMover(start,new Vec3(1,0,0),Vec3.ZERO));
composite.add(10,new dev.xkmc.danmakuapi.content.spell.mover.RectMover(start,new Vec3(0,0,1),Vec3.ZERO));
check(composite.pos(info.offsetTime(14)).equals(start.add(10,0,5)),"segment displacement was not accumulated");
check(composite.pos(info.offsetTime(9)).equals(start.add(10,0,0)),"segment boundary teleported to origin");
var layers=new LayeredMover(start,java.util.List.of(composite));
check(layers.pos(info.offsetTime(14)).equals(start.add(10,0,5)),"layered composite displacement was ignored");
var empty=new vibe.liteming.gensokyodanmaku.content.spell.mover.CompositeMover();
check(empty.move(info).vec().equals(Vec3.ZERO),"empty composite failed to remain stationary");
var fixed=new FixedDirMover(stationary,new Vec3(0,0,1));
check(fixed.move(info).vec().equals(Vec3.ZERO),"nested stationary mover crashed");
var target=new LivingEntity();target.setPos(new Vec3(20,2,3));
var homing=new HomingMover(new Vec3(0,0,1),1,180,0,target,Vec3.ZERO);
var turn=homing.move(info);check(turn.vec().x>0.99,"living shooter homing target was not refreshed");
target.setPos(new Vec3(1,2,30));check(homing.move(info).vec().z>0.99,"moving target cache did not refresh");
var owner=new LivingEntity();owner.setPos(new Vec3(5,7,9));shooter.owner=owner;
check(locked.pos(info).equals(owner.position().add(0,owner.getBbHeight()/2,0)),"attached ignored ordinary living owner");
check(Math.abs(Math.toDegrees(locked.move(info).rot().y)-42)<0.001,"attached changed shot rotation to owner facing");
check(attached.pos(info).equals(owner.position().add(0,owner.getBbHeight()/2,0)),"living owner center differs from YH");
var formula=new TranslateMover(Vec3.ZERO,"casterX","casterY","casterZ",Vec3.ZERO,Vec3.ZERO);
check(formula.pos(info).equals(attached.pos(info)),"translate uses owner feet instead of center");
shooter.owner=new Holder();check(locked.pos(info).equals(new Vec3(4,8,12)),"attached ignored holder center");check(formula.pos(info).equals(new Vec3(4,8,12)),"formula ignored holder center");
check(attached.pos(info).equals(new Vec3(4,8,12)),"attached ignored holder center");
shooter.owner=null;check(formula.pos(info).equals(Vec3.ZERO),"missing owner did not preserve spawn snapshot");
System.out.println("PASS: attached/freerot living owners, preserved rotation, composite/layered boundaries, homing and formula fallback");}}
"""
repo=Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory(prefix="gd-mover-owner-") as directory:
 root=Path(directory);files=[]
 for name,source in sources.items():
  path=root/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_text(source,encoding="utf-8");files.append(str(path))
 for name in ["MoverOwner","AttachedMover","AttachedFreeRotMover","TranslateMover","FormulaExpr","HomingMover","CompositeMover","LayeredMover","FixedDirMover"]:
  files.append(str(repo/("src/main/java/"+PREFIX+"content/spell/mover/"+name+".java")))
 files.append(str(repo/("src/main/java/"+PREFIX+"mixin/TargetPosMoverMixin.java")))
 subprocess.run(["javac","-encoding","UTF-8","-d",str(root/"classes"),*files],check=True)
 subprocess.run(["java","-cp",str(root/"classes"),"CheckOwner"],check=True)
