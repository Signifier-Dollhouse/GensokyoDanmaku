"""Run the actual virtual holder against fake transport/world adapters (no game startup).
Checks tick age, packet ordering, reentrant clear and client cache removal.
Does not verify Mixin application, in-game rendering or real networking.
Requires Java 21 on PATH. Run: python tools/check_virtual_danmaku_lifecycle.py
"""
from pathlib import Path
import subprocess
import tempfile

SOURCES = {'Check.java': 'import vibe.liteming.gensokyodanmaku.content.entity.danmaku.VirtualDanmakuHolder;\n'
               'import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;\n'
               'import dev.xkmc.danmakuapi.init.DanmakuAPI;\n'
               'import net.minecraft.world.entity.LivingEntity;\n'
               'public class Check {\n'
               ' static void check(boolean b,String m){if(!b)throw new AssertionError(m);}\n'
               ' public static void main(String[] args){\n'
               '  var host=new LivingEntity();\n'
               '  var h=new VirtualDanmakuHolder();var p=new '
               'SimplifiedProjectile(1);p.action=()->p.valid=false;h.shoot(p);h.tickDanmaku(host,host);\n'
               '  check(DanmakuAPI.events.equals(java.util.List.of("spawn:1","erase:1")),"spawn/discard '
               'packet order: "+DanmakuAPI.events);check(h.isEmpty(),"discard must leave holder");\n'
               '  DanmakuAPI.events.clear();var h2=new VirtualDanmakuHolder();var a=new '
               'SimplifiedProjectile(2);var b=new '
               'SimplifiedProjectile(3);a.action=()->h2.erase(host,null);h2.shoot(a);h2.shoot(b);h2.tickDanmaku(host,host);\n'
               '  check(h2.isEmpty(),"Bomb must clear holder");check(!a.valid && !b.valid,"Bomb must '
               'invalidate server objects");check(b.ticks==0,"erased bullet ticked after '
               'Bomb");check(DanmakuAPI.events.equals(java.util.List.of("spawn:2","spawn:3","erase:2","erase:3")),"Bomb '
               'order: "+DanmakuAPI.events);\n'
               '  DanmakuAPI.events.clear();var h3=new VirtualDanmakuHolder();var c=new '
               'SimplifiedProjectile(4);c.action=()->{var child=new '
               'SimplifiedProjectile(5);h3.shoot(child);child.markErased(false);c.valid=false;};h3.shoot(c);h3.tickDanmaku(host,host);\n'
               '  check(!DanmakuAPI.events.contains("spawn:5"),"erased callback child resurrected");\n'
               '  System.out.println("PASS: first-tick discard order, reentrant Bomb clear, erased child '
               'never spawned");\n'
               ' }\n'
               '}',
 'dev/xkmc/danmakuapi/content/virtual/DanmakuManager.java': 'package dev.xkmc.danmakuapi.content.virtual;\n'
                                                            'public class DanmakuManager { public static '
                                                            'void '
                                                            'send(net.minecraft.world.entity.LivingEntity '
                                                            'h,java.util.List<dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile> '
                                                            'ps){for(var '
                                                            'p:ps)dev.xkmc.danmakuapi.init.DanmakuAPI.events.add("spawn:"+p.id);} '
                                                            '}',
 'dev/xkmc/danmakuapi/content/virtual/EraseDanmakuToClient.java': 'package '
                                                                  'dev.xkmc.danmakuapi.content.virtual;\n'
                                                                  'public record EraseDanmakuToClient(int '
                                                                  'id,boolean kill) {public static '
                                                                  'EraseDanmakuToClient '
                                                                  'of(dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile '
                                                                  'p,boolean k){return new '
                                                                  'EraseDanmakuToClient(p.id,k);} public '
                                                                  'String toString(){return "erase:"+id;}}',
 'dev/xkmc/danmakuapi/init/DanmakuAPI.java': 'package dev.xkmc.danmakuapi.init;\n'
                                             'public class DanmakuAPI { public static final '
                                             'java.util.List<String> events=new java.util.ArrayList<>(); '
                                             'public static Handler HANDLER=new Handler(); public static '
                                             'class Handler {public void toClientPlayer(Object packet,Object '
                                             'p){events.add(packet.toString());}} }',
 'dev/xkmc/fastprojectileapi/collision/UserCacheHolder.java': 'package '
                                                              'dev.xkmc.fastprojectileapi.collision;\n'
                                                              'public class UserCacheHolder {public UserCacheHolder(){} public UserCacheHolder get(net.minecraft.server.level.ServerLevel l,net.minecraft.world.entity.LivingEntity e){return this;}}',
 'dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.java': 'package dev.xkmc.fastprojectileapi.entity;\n'
                                                                'public class SimplifiedProjectile extends '
                                                                'net.minecraft.world.entity.Entity {\n'
                                                                ' public final int id; public net.minecraft.world.entity.Entity owner; public boolean '
                                                                'valid=true; public int ticks; public '
                                                                'Runnable action=()->{};\n'
                                                                ' public SimplifiedProjectile(int '
                                                                'id){this.id=id;} public void '
                                                                'tick(){ticks++;action.run();} public '
                                                                'boolean isValid(){return valid;} public '
                                                                'void poof(){} public void '
                                                                'markErased(boolean k){valid=false;} public net.minecraft.world.entity.Entity getOwner(){return owner;}\n'
                                                                '}',
 'net/minecraft/server/level/ServerLevel.java': 'package net.minecraft.server.level;\n'
                                                'public class ServerLevel extends '
                                                'net.minecraft.world.level.Level {\n'
                                                ' public ChunkSource getChunkSource(){return new '
                                                'ChunkSource();}\n'
                                                ' public static class ChunkSource {public ChunkMap '
                                                'chunkMap=new ChunkMap();}\n'
                                                ' public static class ChunkMap {public '
                                                'java.util.List<Object> '
                                                'getPlayers(net.minecraft.world.level.ChunkPos p,boolean '
                                                'b){return java.util.List.of(new Object());}}\n'
                                                '}',
 'net/minecraft/world/entity/Entity.java': 'package net.minecraft.world.entity;\n'
                                           'public class Entity {public net.minecraft.world.phys.Vec3 '
                                           'position(){return new net.minecraft.world.phys.Vec3();}}',
 'net/minecraft/world/entity/LivingEntity.java': 'package net.minecraft.world.entity;\n'
                                                 'public class LivingEntity extends Entity { public '
                                                 'net.minecraft.world.level.Level level(){return new '
                                                 'net.minecraft.server.level.ServerLevel();} public Object '
                                                 'blockPosition(){return null;} }',
 'net/minecraft/world/entity/player/Player.java': 'package net.minecraft.world.entity.player;\n'
                                                  'public class Player extends '
                                                  'net.minecraft.world.entity.LivingEntity {}',
 'net/minecraft/world/level/ChunkPos.java': 'package net.minecraft.world.level;\n'
                                            'public class ChunkPos {public ChunkPos(Object p){}}',
 'net/minecraft/world/level/Level.java': 'package net.minecraft.world.level;\npublic class Level {public long time;public long getGameTime(){return time;}}',
 'net/minecraft/world/phys/Vec3.java': 'package net.minecraft.world.phys;\n'
                                       'public class Vec3 { public double distanceToSqr(Vec3 v){return 0;} }'}


# Model the external tick wrapper explicitly; SimplifiedProjectile.tick does not age itself.
SOURCES['dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.java'] = SOURCES[
    'dev/xkmc/fastprojectileapi/entity/SimplifiedProjectile.java'].replace(
        'public int ticks;', 'public int ticks, tickCount, snapshots; public double x, oldX;').replace(
        'tick(){ticks++;action.run();}',
        'setOldPosAndRot(){snapshots++;oldX=x;} public int getId(){return id;} '
        'public void tick(){ticks++;action.run();}')
SOURCES['Check.java'] = SOURCES['Check.java'].replace(
    'System.out.println(', '''var h4=new VirtualDanmakuHolder();var moving=new SimplifiedProjectile(6);
  moving.action=()->{check(moving.snapshots==moving.tickCount,"snapshot/age order");
   check(moving.oldX==moving.tickCount-1,"previous transform not captured");
   moving.x=moving.tickCount;if(moving.tickCount>=3)moving.valid=false;};h4.shoot(moving);
  h4.tickDanmaku(host,host);h4.tickDanmaku(host,host);h4.tickDanmaku(host,host);
  check(moving.tickCount==3 && moving.x==3 && h4.isEmpty(),"age-based motion/lifetime stalled");
  var h5=new VirtualDanmakuHolder();var laser=new SimplifiedProjectile(7);final int[] hits={0};
  laser.action=()->{if(laser.tickCount>2 && laser.tickCount<5)hits[0]++;};h5.shoot(laser);
  for(int i=0;i<6;i++)h5.tickDanmaku(host,host);
  check(hits[0]==2,"laser never enters its active age window");
  ClientEraseCheck.run();
  System.out.println("PASS: server age/motion/lifetime, laser age window, immediate/idempotent client erasure");
  System.out.println(''')

SOURCES.update({
    'vibe/liteming/gensokyodanmaku/content/entity/danmaku/LaserProjectionToClient.java':
        'package vibe.liteming.gensokyodanmaku.content.entity.danmaku; public class LaserProjectionToClient '
        '{public static void send(net.minecraft.world.entity.LivingEntity h, '
        'java.util.List<? extends dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile> p){}}',
    'vibe/liteming/gensokyodanmaku/content/entity/danmaku/RuntimeDanmakuLaserEntity.java':
        'package vibe.liteming.gensokyodanmaku.content.entity.danmaku; public class RuntimeDanmakuLaserEntity '
        'extends dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile '
        '{public double projection=-1;public RuntimeDanmakuLaserEntity(){super(20);}public RuntimeDanmakuLaserEntity(int id){super(id);}public void applyWallProjection(double d){projection=d;}}',
    'dev/xkmc/danmakuapi/content/virtual/ClientDanmakuCache.java':
        'package dev.xkmc.danmakuapi.content.virtual; public class ClientDanmakuCache {}',
    'it/unimi/dsi/fastutil/ints/Int2ObjectOpenHashMap.java':
        'package it.unimi.dsi.fastutil.ints; public class Int2ObjectOpenHashMap<T> '
        'extends java.util.HashMap<Integer,T> {public java.util.Set<java.util.Map.Entry<Integer,T>> int2ObjectEntrySet(){return entrySet();}}',
    'it/unimi/dsi/fastutil/ints/Int2LongOpenHashMap.java': '''
package it.unimi.dsi.fastutil.ints;
public class Int2LongOpenHashMap extends java.util.HashMap<Integer,Long> {
 public record Entry(long getLongValue){}
 public java.util.Set<Entry> int2LongEntrySet(){return new java.util.AbstractSet<>(){
  public int size(){return Int2LongOpenHashMap.this.size();}
  public java.util.Iterator<Entry> iterator(){var iter=entrySet().iterator();return new java.util.Iterator<>(){
   public boolean hasNext(){return iter.hasNext();}public Entry next(){return new Entry(iter.next().getValue());}
   public void remove(){iter.remove();}
  };}
 };}
}''',
    'org/spongepowered/asm/mixin/Mixin.java':
        'package org.spongepowered.asm.mixin; public @interface Mixin {Class<?> value();boolean remap();}',
    'org/spongepowered/asm/mixin/Final.java':
        'package org.spongepowered.asm.mixin; public @interface Final {}',
    'org/spongepowered/asm/mixin/Shadow.java':
        'package org.spongepowered.asm.mixin; public @interface Shadow {}',
    'org/spongepowered/asm/mixin/Unique.java':
        'package org.spongepowered.asm.mixin; public @interface Unique {}',
    'org/spongepowered/asm/mixin/injection/At.java':
        'package org.spongepowered.asm.mixin.injection; public @interface At {String value();}',
    'org/spongepowered/asm/mixin/injection/Inject.java':
        'package org.spongepowered.asm.mixin.injection; public @interface Inject '
        '{String method();At at();boolean cancellable() default false;}',
    'org/spongepowered/asm/mixin/injection/callback/CallbackInfo.java':
        'package org.spongepowered.asm.mixin.injection.callback; public class CallbackInfo '
        '{public boolean cancelled;public void cancel(){cancelled=true;}}',
    'ClientEraseCheck.java': '''
import vibe.liteming.gensokyodanmaku.mixin.client.ClientDanmakuCacheMixin;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
public class ClientEraseCheck {
 static void invoke(ClientDanmakuCacheMixin cache,String name,Class<?>[] types,Object... args)throws ReflectiveOperationException{
  var method=ClientDanmakuCacheMixin.class.getDeclaredMethod(name,types);method.setAccessible(true);method.invoke(cache,args);
 }
 static boolean spawn(ClientDanmakuCacheMixin cache,SimplifiedProjectile p,java.util.LinkedList<SimplifiedProjectile> all,
   Int2ObjectOpenHashMap<SimplifiedProjectile> map)throws ReflectiveOperationException{
  var ci=new CallbackInfo();var types=new Class<?>[]{SimplifiedProjectile.class,CallbackInfo.class};
  invoke(cache,"gensokyoDanmaku$guardSpawn",types,p,ci);if(ci.cancelled)return false;
  all.add(p);map.put(p.getId(),p);invoke(cache,"gensokyoDanmaku$restoreProjection",types,p,new CallbackInfo());return true;
 }
 public static void run() {
  try {
   var cache=new ClientDanmakuCacheMixin(){};
   var all=new java.util.LinkedList<SimplifiedProjectile>();
   var map=new Int2ObjectOpenHashMap<SimplifiedProjectile>();
   var level=new net.minecraft.world.level.Level();
   var levelField=ClientDanmakuCacheMixin.class.getDeclaredField("level");levelField.setAccessible(true);levelField.set(cache,level);
   var p=new SimplifiedProjectile(10);var other=new SimplifiedProjectile(11);
   all.add(p);all.add(other);map.put(10,p);map.put(11,other);
   for(var name:java.util.List.of("all","map")){
    var f=ClientDanmakuCacheMixin.class.getDeclaredField(name);f.setAccessible(true);
    f.set(cache,name.equals("all")?all:map);
   }
   var erase=ClientDanmakuCacheMixin.class.getDeclaredMethod(
    "gensokyoDanmaku$eraseImmediately",int.class,boolean.class,CallbackInfo.class);
   erase.setAccessible(true);var ci=new CallbackInfo();erase.invoke(cache,10,false,ci);
   Check.check(ci.cancelled && !p.valid && !map.containsKey(10) && !all.contains(p),
    "discard left projectile in render list");
   erase.invoke(cache,10,false,new CallbackInfo());
   erase.invoke(cache,999,true,new CallbackInfo());
   Check.check(all.size()==1 && map.size()==1 && other.valid,"erasure touched unrelated bullet");
   var late=new SimplifiedProjectile(999);
   Check.check(!spawn(cache,late,all,map) && !late.valid,"erase-before-spawn resurrected projectile");
   Check.check(!spawn(cache,new SimplifiedProjectile(11),all,map) && all.size()==1 && map.get(11)==other,"duplicate spawn replaced/duplicated live object");
   cache.gensokyoDanmaku$applyLaserProjection(30,4.5);
   var laser=new vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity(30);
   Check.check(spawn(cache,laser,all,map) && laser.projection==4.5,"projection-before-spawn lost wall clipping");
   cache.gensokyoDanmaku$applyLaserProjection(30,-1);
   Check.check(laser.projection==-1,"existing laser failed to clear wall projection");
   cache.gensokyoDanmaku$applyLaserProjection(40,6);
   cache.gensokyoDanmaku$eraseBatch(new int[]{11,40,888},false);
   Check.check(!other.valid && !map.containsKey(11) && !spawn(cache,new SimplifiedProjectile(888),all,map),"batch erase lost tombstone/removal");
   level.time=200;
   Check.check(!spawn(cache,new SimplifiedProjectile(999),all,map),"tombstone expired at inclusive boundary");
   level.time=201;
   Check.check(spawn(cache,new SimplifiedProjectile(999),all,map),"expired tombstone blocked ID reuse");
   var oldProjection=new vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity(40);
   Check.check(spawn(cache,oldProjection,all,map) && oldProjection.projection==-1,"erase retained stale pending wall projection");
   cache.gensokyoDanmaku$applyLaserProjection(50,9);
   level.time=402;
   invoke(cache,"gensokyoDanmaku$expirePendingState",new Class<?>[]{CallbackInfo.class},new CallbackInfo());
   var expiredProjection=new vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity(50);
   Check.check(spawn(cache,expiredProjection,all,map) && expiredProjection.projection==-1,"expired projection applied to later spawn");
   for(var name:java.util.List.of("gensokyoDanmaku$erasedIds","gensokyoDanmaku$pendingProjections")){
    var f=ClientDanmakuCacheMixin.class.getDeclaredField(name);f.setAccessible(true);
    Check.check(((java.util.Map<?,?>)f.get(cache)).isEmpty(),"pending cache did not expire: "+name);
   }
   System.out.println("PASS: erase-before-spawn, duplicate IDs, pending laser projection, batch erasure, expiry and ID reuse");
  } catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
 }
}''',
})


# Transport adapters follow the bounded GD transport; production holder/mixin
# remain the code under test. Full spawn batching is covered by check_danmaku_network.
SOURCES.update({
    'vibe/liteming/gensokyodanmaku/content/entity/danmaku/DanmakuNetwork.java': '''
package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
public class DanmakuNetwork {
 public static final int MAX_PER_PACKET=2000;
 public static void send(net.minecraft.world.entity.LivingEntity h,java.util.List<dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile> ps){
  dev.xkmc.danmakuapi.content.virtual.DanmakuManager.send(h,ps);
 }
}''',
    'vibe/liteming/gensokyodanmaku/content/entity/danmaku/BatchEraseDanmakuToClient.java': '''
package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
public record BatchEraseDanmakuToClient(int[] ids,boolean kill) {}''',
    'vibe/liteming/gensokyodanmaku/init/GensokyoDanmaku.java': '''
package vibe.liteming.gensokyodanmaku.init;
public class GensokyoDanmaku {
 public static final Handler HANDLER=new Handler();public static class Handler {
 public void toClientPlayer(vibe.liteming.gensokyodanmaku.content.entity.danmaku.BatchEraseDanmakuToClient p,Object player){
  for(int id:p.ids())dev.xkmc.danmakuapi.init.DanmakuAPI.events.add("erase:"+id);
 }}
}''',
    'it/unimi/dsi/fastutil/ints/IntArrayList.java': '''
package it.unimi.dsi.fastutil.ints;
public class IntArrayList extends java.util.ArrayList<Integer> {
 public int[] toIntArray(){return stream().mapToInt(i->i).toArray();}
}''',
    'it/unimi/dsi/fastutil/ints/IntOpenHashSet.java': '''
package it.unimi.dsi.fastutil.ints;
public class IntOpenHashSet extends java.util.HashSet<Integer> {
 public IntOpenHashSet(int[] ids){for(int id:ids)add(id);}
}''',
    'vibe/liteming/gensokyodanmaku/content/entity/danmaku/DanmakuMotionToClient.java': '''
package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
public class DanmakuMotionToClient {
 public record Reset(int id){}
 public static void send(net.minecraft.world.entity.LivingEntity host,java.util.List<dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile> p){}
}''',
    'vibe/liteming/gensokyodanmaku/content/entity/danmaku/RuntimeDanmakuBulletEntity.java': '''
package vibe.liteming.gensokyodanmaku.content.entity.danmaku;
public class RuntimeDanmakuBulletEntity extends dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile {
 public RuntimeDanmakuBulletEntity(){super(21);}public void applyMotionReset(DanmakuMotionToClient.Reset reset){}
}''',
})
def main():
    repo = Path(__file__).resolve().parents[1]
    with tempfile.TemporaryDirectory(prefix="gd-lifecycle-") as directory:
        root = Path(directory)
        files = []
        for name, source in SOURCES.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source, encoding="utf-8")
            files.append(str(path))
        files.append(str(repo / "src/main/java/vibe/liteming/gensokyodanmaku/content/entity/danmaku/VirtualDanmakuHolder.java"))
        files.append(str(repo / "src/main/java/vibe/liteming/gensokyodanmaku/content/entity/danmaku/RetainedDanmakuOwner.java"))
        files.append(str(repo / "src/main/java/vibe/liteming/gensokyodanmaku/mixin/client/ClientDanmakuCacheMixin.java"))
        files.append(str(repo / "src/main/java/vibe/liteming/gensokyodanmaku/content/entity/danmaku/LaserProjectionAccess.java"))
        files.append(str(repo / "src/main/java/vibe/liteming/gensokyodanmaku/content/entity/danmaku/DanmakuErasureAccess.java"))
        files.append(str(repo / "src/main/java/vibe/liteming/gensokyodanmaku/content/entity/danmaku/DanmakuMotionAccess.java"))
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(root / "classes"), *files], check=True)
        subprocess.run(["java", "-cp", str(root / "classes"), "Check"], check=True)


if __name__ == "__main__":
    main()
