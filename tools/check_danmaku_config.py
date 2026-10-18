"""Run real GD damage policy and render arithmetic against small world adapters.
Does not validate Minecraft rendering, registry loading, mixins or multiplayer transport.
"""
from pathlib import Path
import subprocess
import tempfile

PREFIX = "vibe/liteming/gensokyodanmaku/"
SOURCES = {
    "net/minecraft/world/entity/Entity.java": """package net.minecraft.world.entity;
public class Entity { public Entity owner; public Entity getOwner(){return owner;} }""",
    "net/minecraft/world/damagesource/DamageSource.java": """package net.minecraft.world.damagesource;
public record DamageSource(net.minecraft.world.entity.Entity getDirectEntity) {}""",
    "net/minecraft/world/entity/LivingEntity.java": """package net.minecraft.world.entity;
import net.minecraft.world.damagesource.DamageSource;
public class LivingEntity extends Entity {
public int hurtTime,hits;public DamageSource last;public float health=20;
public DamageSource getLastDamageSource(){return last;}
public boolean hurt(DamageSource source,float amount){last=source;hurtTime=10;hits++;health-=amount;return true;}
}""",
    "net/minecraft/world/entity/player/Player.java": """package net.minecraft.world.entity.player;
public class Player extends net.minecraft.world.entity.LivingEntity {}""",
    "dev/xkmc/danmakuapi/api/IDanmakuEntity.java": """package dev.xkmc.danmakuapi.api;
import net.minecraft.world.entity.*;import net.minecraft.world.damagesource.DamageSource;
public interface IDanmakuEntity { Entity self(); DamageSource source(); float damage(Entity target); }""",
    "dev/xkmc/danmakuapi/api/IYoukaiEntity.java": """package dev.xkmc.danmakuapi.api;
import net.minecraft.world.entity.*;import net.minecraft.world.damagesource.DamageSource;
public interface IYoukaiEntity { void danmakuHitTarget(IDanmakuEntity dan,DamageSource source,LivingEntity target); }""",
    PREFIX + "init/data/YHModConfig.java": """package vibe.liteming.gensokyodanmaku.init.data;
public class YHModConfig { public static final YHModConfig COMMON=new YHModConfig();
public final Flag invulFrameForDanmaku=new Flag(); public static class Flag {public boolean value=true;public boolean get(){return value;}} }""",
    PREFIX + "content/entity/danmaku/CheckConfig.java": """package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
import dev.xkmc.danmakuapi.api.*;
import net.minecraft.world.entity.*;import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.DanmakuVisualMath;
public class CheckConfig {
static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
static class Bullet extends Entity implements IDanmakuEntity {
public Entity self(){return this;}public DamageSource source(){return new DamageSource(this);}
public float damage(Entity target){return 3;}}
static class Youkai extends LivingEntity implements IYoukaiEntity {
int dispatched;public void danmakuHitTarget(IDanmakuEntity dan,DamageSource source,LivingEntity target){dispatched++;target.hurt(source,dan.damage(target));}}
public static void main(String[] args){
var first=new Bullet();var second=new Bullet();var mob=new LivingEntity();
DanmakuDamagePolicy.hurt(first,mob);DanmakuDamagePolicy.hurt(second,mob);
check(mob.hits==1 && mob.health==17,"enabled frames failed to protect a mob from a second bullet");
YHModConfig.COMMON.invulFrameForDanmaku.value=false;
DanmakuDamagePolicy.hurt(second,mob);check(mob.hits==2 && mob.health==14,"disabled frames still swallowed mob damage");
var player=new Player();DanmakuDamagePolicy.hurt(first,player);DanmakuDamagePolicy.hurt(second,player);
check(player.hits==1,"disabled mob frames leaked into player protection");
var youkai=new Youkai();DanmakuDamagePolicy.hurt(first,youkai);DanmakuDamagePolicy.hurt(second,youkai);
check(youkai.hits==1,"disabled mob frames leaked into youkai protection");
var caster=new Youkai();first.owner=caster;var other=new LivingEntity();DanmakuDamagePolicy.hurt(first,other);
check(caster.dispatched==1 && other.hits==1,"youkai owner damage hook bypassed");first.owner=null;
YHModConfig.COMMON.invulFrameForDanmaku.value=true;
var melee=new LivingEntity();melee.hurtTime=10;melee.last=new DamageSource(new Entity());DanmakuDamagePolicy.hurt(first,melee);
check(melee.hits==1,"unrelated melee damage incorrectly blocks first danmaku hit");
check(DanmakuVisualMath.meshDetail(12,2,true,4,24)==18,"adaptive radius scaling");
check(DanmakuVisualMath.meshDetail(8,2,true,4,24)==12,"adaptive ignores configured base");
check(DanmakuVisualMath.meshDetail(12,2,false,4,24)==12,"disabled adaptive still changes detail");
check(DanmakuVisualMath.meshDetail(24,100,true,4,24)==24,"mesh cap");
check(DanmakuVisualMath.distanceFade(4,8,64,0.5)==1,"near fade");
check(DanmakuVisualMath.distanceFade(64,8,64,0.5)==0.5,"far fade");
check(Double.isFinite(DanmakuVisualMath.distanceFade(8,8,8,1)),"equal fade boundaries produce NaN");
check(DanmakuVisualMath.distanceFade(30,64,8,1)==1,"reversed fade boundaries hide near bullets");
System.out.println("PASS: configurable mob frame damage; player/youkai protection; owner hooks; mesh base/adaptive/caps; fade boundaries");
}}
""",
}


def main():
    repo = Path(__file__).resolve().parents[1]
    with tempfile.TemporaryDirectory(prefix="gd-config-") as directory:
        root = Path(directory)
        files = []
        for name, source in SOURCES.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source, encoding="utf-8")
            files.append(str(path))
        for name in ["content/entity/danmaku/DanmakuDamagePolicy.java", "client/render/danmaku/DanmakuVisualMath.java"]:
            files.append(str(repo / ("src/main/java/" + PREFIX + name)))
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(root / "classes"), *files], check=True)
        subprocess.run(["java", "-cp", str(root / "classes"), PREFIX.replace("/", ".") + "content.entity.danmaku.CheckConfig"], check=True)


if __name__ == "__main__":
    main()
