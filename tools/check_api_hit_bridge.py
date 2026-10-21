"""Execute the production native API bridge/damage policy with world adapters, not Mixin."""
from pathlib import Path
import subprocess
import tempfile
from check_danmaku_config import SOURCES, PREFIX
from check_player_clone_lifecycle import method


def main():
    sources = dict(SOURCES)
    sources.pop(PREFIX + "content/entity/danmaku/CheckConfig.java")
    sources["net/minecraft/world/entity/Entity.java"] = """package net.minecraft.world.entity;
public class Entity {public Entity owner;public boolean allied;public Level world=new Level();
public Entity getOwner(){return owner;}public Level level(){return world;}
public boolean isAlliedTo(Entity e){return allied;}
public static class Level {public boolean isClientSide;public boolean isClientSide(){return isClientSide;}}}
"""
    sources["net/minecraft/server/level/ServerPlayer.java"] = """package net.minecraft.server.level;
public class ServerPlayer extends net.minecraft.world.entity.player.Player {
public boolean eligible=true;
public final vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability cap=new vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability();}
"""
    sources["net/minecraft/world/phys/EntityHitResult.java"] = """package net.minecraft.world.phys;
public record EntityHitResult(net.minecraft.world.entity.Entity getEntity){}
"""
    sources["net/neoforged/neoforge/entity/PartEntity.java"] = """package net.neoforged.neoforge.entity;
public class PartEntity<T extends net.minecraft.world.entity.Entity> extends net.minecraft.world.entity.Entity {
private final T parent;public PartEntity(T p){parent=p;}public T getParent(){return parent;}}
"""
    key = "dev/xkmc/danmakuapi/api/IYoukaiEntity.java"
    sources[key] = sources[key].replace("void danmakuHitTarget", "void onDanmakuHit(LivingEntity target,IDanmakuEntity dan);void danmakuHitTarget")
    sources[PREFIX + "content/capability/GrazeCapability.java"] = """package vibe.liteming.gensokyodanmaku.content.capability;
import net.minecraft.world.entity.LivingEntity;import net.minecraft.server.level.ServerPlayer;
public class GrazeCapability {
public static final Holder HOLDER=new Holder();public static class Holder{public GrazeCapability get(ServerPlayer p){return p.cap;}}
public boolean allowed=true,hurtAllowed=true;public int contacts,attempts,playerSpellContacts;public LivingEntity source,lastTarget;
public boolean prepareDanmakuHitContext(LivingEntity s){attempts++;source=s;return allowed;}
public void performDanmakuHit(LivingEntity s,float damage){contacts++;source=s;}
public void performDanmakuHit(LivingEntity s,float damage,boolean playerSpell){performDanmakuHit(s,damage);if(playerSpell)playerSpellContacts++;}
public boolean shouldHurt(LivingEntity t){lastTarget=t;return hurtAllowed;}
}
"""
    sources[PREFIX + "content/capability/GrazeHelper.java"] = """package vibe.liteming.gensokyodanmaku.content.capability;
public class GrazeHelper {public static boolean canReceiveDanmaku(net.minecraft.server.level.ServerPlayer p){return p.eligible;}}"""
    sources["dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.java"] = """package dev.xkmc.fastprojectileapi.entity;
public class SimplifiedProjectile extends net.minecraft.world.entity.Entity {}"""
    key = "dev/xkmc/danmakuapi/api/IDanmakuEntity.java"
    sources[key] = sources[key].replace("Entity self();", "Entity self();default void hurtTarget(net.minecraft.world.phys.EntityHitResult hit){}")
    repo = Path(__file__).resolve().parents[1]
    runtime = (repo / ("src/main/java/" + PREFIX + "content/entity/danmaku/RuntimeDanmakuSupport.java")).read_text(encoding="utf-8")
    sources[PREFIX + "content/entity/danmaku/RuntimeDanmakuSupport.java"] = """package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import net.minecraft.world.entity.*;import net.minecraft.server.level.ServerPlayer;import net.minecraft.world.phys.EntityHitResult;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
public class RuntimeDanmakuSupport {""" + method(runtime, "static void hurtTarget(").replace("static void", "public static void", 1) + "}"
    for name in ("RuntimeDanmakuBulletEntity", "RuntimeDanmakuLaserEntity"):
        sources[PREFIX + "content/entity/danmaku/" + name + ".java"] = "package vibe.liteming.gensokyodanmaku.content.entity.danmaku;public class " + name + " extends dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile {public boolean isPlayerSpellProjectile(){return true;}}"
    sources["CheckApiHitBridge.java"] = """
import dev.xkmc.danmakuapi.api.*;import net.minecraft.world.entity.*;import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.entity.PartEntity;
import vibe.liteming.gensokyodanmaku.compat.stg.DanmakuApiStgBridge;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuSupport;
public class CheckApiHitBridge {
static class Shot extends dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile implements IDanmakuEntity {
public Entity self(){return this;}public float damage(Entity e){return 3;}public DamageSource source(){return new DamageSource(this);}}
static class Youkai extends LivingEntity implements IYoukaiEntity {
int hits;public void onDanmakuHit(LivingEntity t,IDanmakuEntity d){hits++;}
public void danmakuHitTarget(IDanmakuEntity d,DamageSource s,LivingEntity t){t.hurt(s,d.damage(t));onDanmakuHit(t,d);}}
static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
static boolean runtime;
static boolean hit(Shot shot,Entity target){if(runtime){RuntimeDanmakuSupport.hurtTarget(shot,new EntityHitResult(target));return true;}return DanmakuApiStgBridge.handleHit(shot,new EntityHitResult(target));}
static void run(){
var shot=new Shot();var victim=new ServerPlayer();var attacker=new ServerPlayer();
shot.owner=attacker;attacker.world=victim.world;
check(hit(shot,victim)&&victim.cap.contacts==1&&victim.hits==0,"loose PvP bypassed STG resources");
victim.cap.allowed=false;check(hit(shot,victim)&&victim.hits==1&&victim.cap.contacts==1,"non-STG player lost YH health fallback");
hit(shot,victim);check(victim.hits==1,"non-STG player lost danmaku hurt-frame protection");
victim.eligible=false;victim.hurtTime=0;hit(shot,victim);check(victim.hits==1,"creative/spectator/beaten eligibility bypassed");
victim.eligible=true;attacker.allied=true;hit(shot,victim);check(victim.hits==1,"allied player health damaged");attacker.allied=false;
victim.cap.allowed=true;var mob=new LivingEntity();mob.world=victim.world;shot.owner=mob;
hit(shot,new PartEntity<>(new PartEntity<>(victim)));check(victim.cap.contacts==2&&victim.cap.source==mob,"ordinary mob or multipart bypassed STG");
var youkai=new Youkai();youkai.world=victim.world;shot.owner=youkai;hit(shot,victim);
check(youkai.hits==1&&victim.cap.contacts==3,"Youkai STG callback missing");
shot.owner=victim;hit(shot,victim);check(victim.cap.contacts==3,"self hit reached resource engine");
shot.owner=new LivingEntity();hit(shot,victim);check(victim.cap.contacts==3,"cross-world hit reached resource engine");
shot.owner=null;check(hit(shot,victim)&&victim.hits==1,"ownerless shot hurt player health");
shot.owner=attacker;var target=new LivingEntity();hit(shot,target);
check(attacker.cap.lastTarget==target&&target.hits==1,"player shot skipped actual-hit session policy");
attacker.cap.hurtAllowed=false;var friendly=new LivingEntity();hit(shot,friendly);check(friendly.hits==0,"rejected mob target took damage");
attacker.cap.hurtAllowed=true;YHModConfig.COMMON.invulFrameForDanmaku.value=false;
hit(shot,target);check(target.hits==2,"native API hit ignored disabled frame guard");
YHModConfig.COMMON.invulFrameForDanmaku.value=true;hit(shot,target);check(target.hits==2,"native API hit ignored enabled frame guard");
if(!runtime)check(!hit(shot,new Entity()),"non-living API fallback swallowed");
shot.world.isClientSide=true;hit(shot,victim);check(victim.cap.contacts==3,"client decided damage");
}
public static void main(String[] args){run();runtime=true;run();
System.out.println("PASS: API and runtime STG/HP routing, protected players, multipart, owner guards, session policy and frame config");
}}
"""
    repo = Path(__file__).resolve().parents[1]
    with tempfile.TemporaryDirectory(prefix="gd-api-hit-") as directory:
        root = Path(directory)
        files = []
        for name, source in sources.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source, encoding="utf-8")
            files.append(str(path))
        for name in ["compat/stg/DanmakuApiStgBridge.java", "content/entity/danmaku/DanmakuDamagePolicy.java"]:
            files.append(str(repo / ("src/main/java/" + PREFIX + name)))
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(root / "classes"), *files], check=True)
        subprocess.run(["java", "-cp", str(root / "classes"), "CheckApiHitBridge"], check=True)


if __name__ == "__main__":
    main()
