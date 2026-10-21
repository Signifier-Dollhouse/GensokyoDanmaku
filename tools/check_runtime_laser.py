"""Exercise the actual runtime laser against collision/world adapters, without a game.
Does not validate live rendering, Mixin application or network transport.
"""
from pathlib import Path
import subprocess
import tempfile

PREFIX = "vibe/liteming/gensokyodanmaku/"
SOURCES = {
"net/minecraft/world/phys/Vec3.java": """package net.minecraft.world.phys;
public record Vec3(double x,double y,double z){public static final Vec3 ZERO=new Vec3(0,0,0);
public Vec3 add(double x,double y,double z){return new Vec3(this.x+x,this.y+y,this.z+z);}
public Vec3 add(Vec3 v){return add(v.x,v.y,v.z);}public Vec3 subtract(double x,double y,double z){return add(-x,-y,-z);}
public Vec3 scale(double s){return new Vec3(x*s,y*s,z*s);}public double distanceTo(Vec3 v){return Math.sqrt(Math.pow(x-v.x,2)+Math.pow(y-v.y,2)+Math.pow(z-v.z,2));}}""",
"net/minecraft/util/Mth.java": "package net.minecraft.util;public class Mth{public static float wrapDegrees(float f){f=f%360;if(f>=180)f-=360;if(f< -180)f+=360;return f;}}",
"net/minecraft/network/RegistryFriendlyByteBuf.java": "package net.minecraft.network;public class RegistryFriendlyByteBuf{}",
"net/minecraft/world/level/Level.java": """package net.minecraft.world.level;
public class Level{public boolean isClientSide(){return false;}}""",
"net/minecraft/world/entity/Entity.java": """package net.minecraft.world.entity;
import net.minecraft.world.phys.Vec3;public class Entity{public double xOld,yOld,zOld;public int tickCount;public float xRotO,yRotO,xRot,yRot;
public void setXRot(float f){xRot=f;}public void setYRot(float f){yRot=f;}public float getXRot(){return xRot;}public float getYRot(){return yRot;}
private Vec3 pos=Vec3.ZERO;public Vec3 position(){return pos;}public void setPos(Vec3 p){pos=p;}
public Vec3 getForward(){return new Vec3(0,0,1);}public Vec3 getDeltaMovement(){return Vec3.ZERO;}
public float getBbHeight(){return 0.4f;}public boolean isAddedToLevel(){return false;}
public net.minecraft.world.level.Level level(){return new net.minecraft.world.level.Level();}public void refreshDimensions(){}}""",
"net/minecraft/world/entity/LivingEntity.java": "package net.minecraft.world.entity;public class LivingEntity extends Entity{}",
"net/minecraft/world/entity/player/Player.java": "package net.minecraft.world.entity.player;public class Player extends net.minecraft.world.entity.LivingEntity{}",
"net/minecraft/world/entity/EntityType.java": "package net.minecraft.world.entity;public class EntityType<T>{}",
"net/minecraft/world/phys/EntityHitResult.java": """package net.minecraft.world.phys;
public class EntityHitResult{public net.minecraft.world.entity.Entity getEntity(){return new net.minecraft.world.entity.LivingEntity();}
public Vec3 getLocation(){return Vec3.ZERO;}}""",
"net/minecraft/world/phys/BlockHitResult.java": """package net.minecraft.world.phys;
public record BlockHitResult(Vec3 getLocation){public Direction getDirection(){return new Direction();}
public static class Direction{public Normal getNormal(){return new Normal();}}
public static class Normal{public int getX(){return 0;}public int getY(){return 0;}public int getZ(){return -1;}}}""",
"dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.java": "package dev.xkmc.fastprojectileapi.entity;public class SimplifiedProjectile extends net.minecraft.world.entity.Entity{protected void updateRotation(net.minecraft.world.phys.Vec3 rot){}}",
"dev/xkmc/fastprojectileapi/collision/LaserHitHelper.java": """package dev.xkmc.fastprojectileapi.collision;
public class LaserHitHelper{public record LaserHitResult(net.minecraft.world.phys.Vec3 dst,net.minecraft.world.phys.BlockHitResult bhit,java.util.List<net.minecraft.world.phys.EntityHitResult> ehit){}}""",
"dev/xkmc/danmakuapi/content/entity/ItemLaserEntity.java": """package dev.xkmc.danmakuapi.content.entity;
import net.minecraft.world.entity.*;import net.minecraft.world.level.Level;
public class ItemLaserEntity extends dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile{
public void readSpawnData(net.minecraft.network.RegistryFriendlyByteBuf b){}
public boolean valid=true;public ItemLaserEntity(EntityType<? extends ItemLaserEntity> t,Level l){}
public ItemLaserEntity(EntityType<? extends ItemLaserEntity> t,LivingEntity o,Level l){}
public float scale(){return 1;}public float effectiveLength(float t){return 80;}public double getLength(){return 80;}
public boolean checkBlockHit(){return true;}public boolean checkEntityHit(){return true;}
public boolean canHitEntity(Entity e){return true;}public Entity getOwner(){return null;}public void setOwner(Entity owner){}
public boolean isValid(){return valid;}public void markErased(boolean k){valid=false;}public void tick(){}
protected void onHit(dev.xkmc.fastprojectileapi.collision.LaserHitHelper.LaserHitResult hit){}}""",
"dev/xkmc/l2serial/serialization/marker/SerialClass.java": "package dev.xkmc.l2serial.serialization.marker;public @interface SerialClass{}",
"dev/xkmc/l2serial/serialization/marker/SerialField.java": "package dev.xkmc.l2serial.serialization.marker;public @interface SerialField{}",
PREFIX+"content/spell/action/HitBehavior.java": "package vibe.liteming.gensokyodanmaku.content.spell.action;public enum HitBehavior{CONTINUE,DISCARD,EXPIRE}",
PREFIX+"content/spell/runtime/SpellHitContext.java": """package vibe.liteming.gensokyodanmaku.content.spell.runtime;
public class SpellHitContext{public enum HitType{ENTITY,BLOCK}public enum HitDisposition{UNRESOLVED,CONTINUE,DISCARD,EXPIRE}
public HitDisposition d=HitDisposition.UNRESOLVED;public HitDisposition disposition(){return d;}
public boolean isTerminal(){return d!=HitDisposition.UNRESOLVED;}public static Object[] lastArgs;
public static SpellHitContext laserHit(Object...args){lastArgs=args;return new SpellHitContext();}}""",
PREFIX+"content/spell/runtime/DanmakuEntityHelper.java": """package vibe.liteming.gensokyodanmaku.content.spell.runtime;
import vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior;
public class DanmakuEntityHelper{public static ProjectileData data;
public static ProjectileData get(Object e){return data;}
public static class Hook{public int calls;public SpellHitContext.HitDisposition disposition;
public boolean hasRuntimeContext(){return true;}public void executeBlockHit(SpellHitContext c){calls++;c.d=disposition;}
public void executeEntityHit(SpellHitContext c){calls++;c.d=disposition;}}
public static class ProjectileData{public Hook onHitBlock,onHitEntity;public HitBehavior hitBehaviorBlock=HitBehavior.CONTINUE,hitBehaviorEntity=HitBehavior.CONTINUE;}}""",
PREFIX+"content/entity/danmaku/RuntimeDanmakuSupport.java": """package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
public class RuntimeDanmakuSupport{public static int expiry,hits;
public static void runExpiry(Object a,Object b,Object c){expiry++;}public static void runNaturalExpiry(Object a){expiry++;}
public static void runTrailBeforeMove(Object a){}public static void hurtTarget(Object a,Object b){hits++;}}""",
PREFIX+"content/entity/danmaku/LaserProjectionToClient.java": """package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
public class LaserProjectionToClient{public static void send(Object h,Object l){}}""",
PREFIX+"content/capability/GrazeCapability.java": """package vibe.liteming.gensokyodanmaku.content.capability;
public class GrazeCapability{public static final GrazeCapability HOLDER=new GrazeCapability();public GrazeCapability get(Object p){return this;}
public boolean canPlayerDanmakuHit(Object e){return true;}}""",
"CheckLaser.java": """import vibe.liteming.gensokyodanmaku.content.entity.danmaku.*;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.*;
import vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior;
import net.minecraft.world.phys.*;import dev.xkmc.fastprojectileapi.collision.LaserHitHelper.LaserHitResult;
public class CheckLaser extends RuntimeDanmakuLaserEntity{
CheckLaser(){super(null,new net.minecraft.world.level.Level());}
static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
public static void main(String[]args){
var turning=new CheckLaser();turning.yRotO=179;
turning.updateRotation(new Vec3(Math.toRadians(80),Math.toRadians(-179),0));
check(Math.abs(turning.getYRot()-181)<0.001,"laser seam unwrap failed");
check(Math.abs(turning.getXRot()-80)<0.001,"laser mover direction was damped instead of projected");
var data=new DanmakuEntityHelper.ProjectileData();DanmakuEntityHelper.data=data;
var wall=new Vec3(0,0.2f,10);var hit=new LaserHitResult(wall,new BlockHitResult(wall),java.util.List.of());
data.hitBehaviorBlock=HitBehavior.DISCARD;var laser=new CheckLaser();laser.onHit(hit);
check(SpellHitContext.lastArgs[2].equals(SpellHitContext.lastArgs[7]),"live callback anchor is not beam start");
check(Math.abs(((Vec3)SpellHitContext.lastArgs[4]).y()-0.2f)<0.001,"live movement start is below beam");
check(laser.isValid(),"fallback DISCARD erased entire beam before rendering");
check(Math.abs(laser.effectiveLength(0)-10)<0.001,"beam not clipped to wall");
check(laser.consumeProjectionDirty() && !laser.consumeProjectionDirty(),"projection must send only changes");
laser.onHit(hit);check(!laser.consumeProjectionDirty(),"unchanged beam generated network update");
laser.onHit(new LaserHitResult(new Vec3(0,0,80),null,java.util.List.of()));
check(laser.effectiveLength(0)==80 && laser.consumeProjectionDirty(),"wall removal left stale clip");
data.hitBehaviorBlock=HitBehavior.EXPIRE;var expiring=new CheckLaser();expiring.onHit(hit);expiring.onHit(hit);
check(expiring.isValid() && RuntimeDanmakuSupport.expiry==1,"wall expiry must run once and keep clipped beam");
data.onHitBlock=new DanmakuEntityHelper.Hook();data.onHitBlock.disposition=SpellHitContext.HitDisposition.DISCARD;
var discarded=new CheckLaser();discarded.onHit(hit);check(!discarded.isValid(),"explicit discard failed");
data.onHitBlock.disposition=SpellHitContext.HitDisposition.CONTINUE;
var continuing=new CheckLaser();continuing.onHit(hit);
check(continuing.isValid() && continuing.effectiveLength(0)==80 && !continuing.checkBlockHit(),"explicit continue clipped beam");
var client=new CheckLaser();client.applyWallProjection(4);check(client.effectiveLength(0)==4,"client projection ignored");
// Hook side effects fire once per beam, while damage remains per contact.
data.onHitBlock=null;data.onHitEntity=new DanmakuEntityHelper.Hook();
data.onHitEntity.disposition=SpellHitContext.HitDisposition.CONTINUE;
data.hitBehaviorEntity=HitBehavior.DISCARD;
var overlap=new LaserHitResult(wall,null,java.util.List.of(new EntityHitResult(),new EntityHitResult()));
int beforeHits=RuntimeDanmakuSupport.hits;
var sustained=new CheckLaser();sustained.onHit(overlap);sustained.onHit(overlap);
check(sustained.isValid(),"remembered CONTINUE lost to fallback on repeated hit");
check(data.onHitEntity.calls==1,"laser callback repeated across entities or ticks");
check(RuntimeDanmakuSupport.hits-beforeHits==4,"callback gate suppressed sustained damage");
data.onHitBlock=new DanmakuEntityHelper.Hook();data.onHitBlock.disposition=SpellHitContext.HitDisposition.UNRESOLVED;
data.hitBehaviorBlock=HitBehavior.DISCARD;
sustained.onHit(hit);check(data.onHitBlock.calls==0,"entity and block hooks used separate one-shot gates");
check(Math.abs(sustained.effectiveLength(0)-10)<0.001,"entity CONTINUE suppressed wall fallback");
var wallFirst=new CheckLaser();wallFirst.onHit(hit);wallFirst.onHit(hit);
check(data.onHitBlock.calls==1,"unresolved wall hook repeated");
data.onHitEntity.calls=0;data.hitBehaviorEntity=HitBehavior.CONTINUE;wallFirst.onHit(overlap);
check(data.onHitEntity.calls==0,"wall and entity did not share callback gate");
System.out.println("PASS: single callback per beam, sustained damage and remembered CONTINUE; wall fallback clips instead of erasing; explicit discard/continue; expiry once; projection changes/clear");
}}""",
}

SOURCES.update({
 PREFIX+"content/entity/danmaku/ProjectileModel.java": "package vibe.liteming.gensokyodanmaku.content.entity.danmaku;public class ProjectileModel{}",
 "net/minecraft/nbt/CompoundTag.java": "package net.minecraft.nbt;public class CompoundTag{}",
 PREFIX+"content/spell/definition/NumberProvider.java": "package vibe.liteming.gensokyodanmaku.content.spell.definition;public interface NumberProvider{}",
 PREFIX+"content/entity/danmaku/ProjectileVisualScale.java": """package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
public class ProjectileVisualScale {
 private float value=1;
 public void configure(float v,vibe.liteming.gensokyodanmaku.content.spell.definition.NumberProvider f){value=v;}
 public float current(){return value;}public boolean update(int tick,Object random){return false;}
}""",
})
SOURCES['net/minecraft/world/entity/Entity.java'] = SOURCES['net/minecraft/world/entity/Entity.java'].replace(
    'public class Entity{', 'public class Entity{protected Object random=new Object();')
SOURCES['dev/xkmc/danmakuapi/content/entity/ItemLaserEntity.java'] = SOURCES[
    'dev/xkmc/danmakuapi/content/entity/ItemLaserEntity.java'].replace(
    'public boolean valid=true;', 'public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){}public boolean valid=true;')


# Use the dependency's actual trajectory evaluators; only Minecraft geometry is adapted.
import zipfile
with zipfile.ZipFile(Path(__file__).resolve().parents[1]/"libs/danmaku_api-3.0.5+7-sources.jar") as archive:
    for name in ["DanmakuMover", "MoverInfo", "TargetPosMover", "RectMover", "CompositeMover", "ZeroMover"]:
        path="dev/xkmc/danmakuapi/content/spell/mover/"+name+".java"
        SOURCES[path]=archive.read(path).decode()
SOURCES["dev/xkmc/danmakuapi/api/IDanmakuEntity.java"]="package dev.xkmc.danmakuapi.api;public interface IDanmakuEntity{dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile self();}"
SOURCES["dev/xkmc/fastprojectileapi/entity/ProjectileMovement.java"]="""package dev.xkmc.fastprojectileapi.entity;
import net.minecraft.world.phys.Vec3;public record ProjectileMovement(Vec3 vec,Vec3 rot){
public static ProjectileMovement of(Vec3 v){return new ProjectileMovement(v,new Vec3(-Math.atan2(v.y,Math.hypot(v.x,v.z)),-Math.atan2(v.x,v.z),0));}}"""
key="net/minecraft/world/phys/Vec3.java"
SOURCES[key]=SOURCES[key].replace("public record Vec3(double x,double y,double z)","public class Vec3").replace(
    "{public static final Vec3 ZERO", "{public final double x,y,z;public Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}public double x(){return x;}public double y(){return y;}public double z(){return z;}public boolean equals(Object o){return o instanceof Vec3 v && distanceTo(v)<1e-9;}public Vec3 subtract(Vec3 v){return subtract(v.x,v.y,v.z);}public double lengthSqr(){return x*x+y*y+z*z;}public static final Vec3 ZERO")
key="net/minecraft/world/entity/Entity.java"
SOURCES[key]=SOURCES[key].replace("public Vec3 getDeltaMovement(){return Vec3.ZERO;}","private Vec3 velocity=Vec3.ZERO;public Vec3 getDeltaMovement(){return velocity;}public void setDeltaMovement(Vec3 v){velocity=v;}")
key="dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.java"
SOURCES[key]=SOURCES[key].replace("protected void updateRotation", "public net.minecraft.world.phys.Vec3 rot(){return new net.minecraft.world.phys.Vec3(Math.toRadians(getXRot()),Math.toRadians(getYRot()),0);}protected void updateRotation")
key="dev/xkmc/danmakuapi/content/entity/ItemLaserEntity.java"
SOURCES[key]=SOURCES[key].replace("SimplifiedProjectile{", "SimplifiedProjectile implements dev.xkmc.danmakuapi.api.IDanmakuEntity{public dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile self(){return this;}public int life=100;public dev.xkmc.danmakuapi.content.spell.mover.DanmakuMover mover;public void setDelayedMover(float a,float b,int c,int d){}protected dev.xkmc.fastprojectileapi.entity.ProjectileMovement updateVelocity(net.minecraft.world.phys.Vec3 v,net.minecraft.world.phys.Vec3 p){return null;}")
SOURCES["CheckLaser.java"]=SOURCES["CheckLaser.java"].replace("var turning=new CheckLaser();", """
var path=new CheckLaser();
path.mover=new dev.xkmc.danmakuapi.content.spell.mover.TargetPosMover(){
public Vec3 pos(dev.xkmc.danmakuapi.content.spell.mover.MoverInfo i){return new Vec3(10,5,2+i.tick());}};
path.initializeMoverAtSpawn();
check(path.beamStart().equals(new Vec3(10,5,2)),"absolute trajectory spawn anchor lost");
check(path.getDeltaMovement().equals(new Vec3(0,0,1)),"first segment velocity not initialized");
check(path.xRotO==path.getXRot() && path.yRotO==path.getYRot(),"initial rotation not synchronized");
path.tickCount=1;
check(path.updateVelocity(path.getDeltaMovement(),path.position()).vec().equals(new Vec3(0,0,1)),"mover sampled entity feet instead of beam start");
var delayed=new CheckLaser();delayed.setBeamStart(new Vec3(2,8,3));delayed.setDelayedMover(0.25f,1,2,3);
delayed.tickCount=3;
check(delayed.updateVelocity(Vec3.ZERO,delayed.position()).vec().equals(new Vec3(0,0,0.25)),"delayed mover introduced vertical drift");
System.out.println("PASS: absolute laser spawn, tangent velocity, initial rotation, beam-anchor movement and delayed trajectory");
var turning=new CheckLaser();""")



# Narrow adapters for newly inherited APIs. Direct callback tests below do not tick
# a world; BulletFlight/LaserFlight broad-phase correctness is checked separately.
SOURCES["org/jetbrains/annotations/Nullable.java"] = "package org.jetbrains.annotations;public @interface Nullable{}"
key="net/minecraft/world/level/Level.java"
SOURCES[key]=SOURCES[key].replace("public boolean isClientSide()", "public java.util.List<net.minecraft.world.entity.player.Player> players(){return java.util.List.of();}public boolean isClientSide()")
key="net/minecraft/world/entity/Entity.java"
SOURCES[key]=SOURCES[key].replace("public void setXRot", "public java.util.UUID getUUID(){return new java.util.UUID(0,1);}public void baseTick(){}public void setXRot",1)
key="dev/xkmc/danmakuapi/content/entity/ItemLaserEntity.java"
SOURCES[key]=SOURCES[key].replace("public boolean valid=true;", "public float damage;public void setup(float damage,int life,float len,boolean wall,net.minecraft.world.phys.Vec3 vec){this.damage=damage;this.life=life;setDeltaMovement(vec);}public boolean valid=true;")
key=PREFIX+"content/entity/danmaku/RuntimeDanmakuSupport.java"
SOURCES[key]=SOURCES[key].replace("public static int expiry,hits;", "public static int expiry,hits;public static void runTrailForFlight(Object a,Object b,Object c,Object d,Object e){}")
SOURCES[PREFIX+"content/capability/GrazeHelper.java"]="package vibe.liteming.gensokyodanmaku.content.capability;public class GrazeHelper{public static boolean isUntargetedPlayerSpellTarget(Object p,Object e){return true;}}"
SOURCES[PREFIX+"content/entity/danmaku/LaserFlight.java"]="""package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
import net.minecraft.world.phys.Vec3;
class LaserFlight {
 Vec3 start(){return Vec3.ZERO;}Vec3 incoming(){return Vec3.ZERO;}Vec3 end(){return Vec3.ZERO;}
 java.util.List<net.minecraft.world.entity.player.Player> grazed(){return java.util.List.of();}
 dev.xkmc.fastprojectileapi.collision.LaserHitHelper.LaserHitResult hit(){return null;}
 void clearCollisionReferences(){}void collect(Object laser,Object movement){}
}"""
SOURCES["dev/xkmc/danmakuapi/content/entity/ItemLaserEntity.java"]=SOURCES["dev/xkmc/danmakuapi/content/entity/ItemLaserEntity.java"].replace("public float scale()", "public void doGraze(net.minecraft.world.entity.player.Player p){}public float scale()")


SOURCES[PREFIX+"content/entity/danmaku/SpellProjectileTargets.java"]="package vibe.liteming.gensokyodanmaku.content.entity.danmaku;public interface SpellProjectileTargets {}"

def main():
    repo=Path(__file__).resolve().parents[1]
    with tempfile.TemporaryDirectory(prefix="gd-laser-") as directory:
        root=Path(directory)
        files=[]
        for name,source in SOURCES.items():
            p=root/name
            p.parent.mkdir(parents=True,exist_ok=True)
            p.write_text(source,encoding="utf-8")
            files.append(str(p))
        files.append(str(repo/("src/main/java/"+PREFIX+"content/spell/mover/CompositeMover.java")))
        for name in ["RuntimeDanmakuLaserEntity.java","LaserBlockHitEffect.java","LaserHitCallbackGate.java","RetainedDanmakuOwner.java"]:
            files.append(str(repo/("src/main/java/"+PREFIX+"content/entity/danmaku/"+name)))
        subprocess.run(["javac","-encoding","UTF-8","-d",str(root/"classes"),*files],check=True)
        subprocess.run(["java","-cp",str(root/"classes"),"CheckLaser"],check=True)

if __name__=="__main__":
    main()
