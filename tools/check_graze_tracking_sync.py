"""Compile the real GD receiver against adapters; verify two-player state isolation.

Does not run Minecraft, NeoForge packet transport or the Mixin transformer.
"""
from pathlib import Path
import subprocess
import tempfile


SOURCES = {
    "net/minecraft/world/entity/player/Player.java": """package net.minecraft.world.entity.player;
public class Player {
 public final java.util.UUID id; public final Level world; public int state; public int tickCount;
 public Player(java.util.UUID id, Level world) {this.id=id;this.world=world;world.players.put(id,this);}
 public Level level(){return world;}
 public static class Level {
  public final java.util.Map<java.util.UUID,Player> players=new java.util.HashMap<>();
  public Player getPlayerByUUID(java.util.UUID id){return players.get(id);}
  public Object registryAccess(){return this;}
 }
}""",
    "dev/xkmc/l2core/capability/player/PlayerCapToClient.java": """package dev.xkmc.l2core.capability.player;
public record PlayerCapToClient(Action action,String holderID,byte[] data,java.util.UUID playerID){
 public enum Action {CLIENT,TRACK,ALL; public final Object pred=this;}
}""",
    "dev/xkmc/l2serial/serialization/codec/PacketCodec.java": """package dev.xkmc.l2serial.serialization.codec;
public class PacketCodec {
 public static Object lastPredicate;
 public static <T> void fromBytes(Object access,byte[] data,Class<T> cls,T target,Object predicate){
  ((vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability)target).owner.state=data[0];
  lastPredicate=predicate;
 }
}""",
    "vibe/liteming/gensokyodanmaku/content/capability/GrazeCapability.java": """package vibe.liteming.gensokyodanmaku.content.capability;
public class GrazeCapability {
 public final net.minecraft.world.entity.player.Player owner;
 private GrazeCapability(net.minecraft.world.entity.player.Player p){owner=p;}
 public static GrazeCapability get(net.minecraft.world.entity.player.Player p){return new GrazeCapability(p);}
 public void markPlayerSpellStatusReceived(int tick){}
}""",
    "vibe/liteming/gensokyodanmaku/init/GensokyoDanmaku.java": """package vibe.liteming.gensokyodanmaku.init;
public class GensokyoDanmaku {
 public static final Attachment GRAZE=new Attachment();
 public static class Attachment {public Holder type(){return new Holder();}}
 public static class Holder {public final String id="gensokyo_danmaku:stg_data";}
}""",
    "org/spongepowered/asm/mixin/Mixin.java": "package org.spongepowered.asm.mixin; public @interface Mixin {Class<?> value(); boolean remap() default true;}",
    "org/spongepowered/asm/mixin/Unique.java": "package org.spongepowered.asm.mixin; public @interface Unique {}",
    "org/spongepowered/asm/mixin/injection/At.java": "package org.spongepowered.asm.mixin.injection; public @interface At {String value();}",
    "org/spongepowered/asm/mixin/injection/Inject.java": "package org.spongepowered.asm.mixin.injection; public @interface Inject {String method(); At at(); boolean cancellable(); boolean remap() default true;}",
    "org/spongepowered/asm/mixin/injection/callback/CallbackInfo.java": "package org.spongepowered.asm.mixin.injection.callback; public class CallbackInfo {public void cancel(){}}",
    "CheckGrazeSync.java": """import java.util.UUID;
import dev.xkmc.l2core.capability.player.PlayerCapToClient;
import dev.xkmc.l2core.capability.player.PlayerCapToClient.Action;
import dev.xkmc.l2serial.serialization.codec.PacketCodec;
import net.minecraft.world.entity.player.Player;
public class CheckGrazeSync {
 static java.lang.reflect.Method apply;
 static boolean receive(Player receiver,UUID subject,Action action,int value,String holder)throws Exception{
  return (boolean)apply.invoke(null,new PlayerCapToClient(action,holder,new byte[]{(byte)value},subject),receiver);
 }
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args)throws Exception{
  apply=Class.forName("vibe.liteming.gensokyodanmaku.mixin.client.GrazeCapabilitySyncMixin")
   .getDeclaredMethod("gd$applyGrazeState",PlayerCapToClient.class,Player.class);apply.setAccessible(true);
  var world=new Player.Level();var local=new Player(UUID.randomUUID(),world);
  var other=new Player(UUID.randomUUID(),world);String gd="gensokyo_danmaku:stg_data";
  check(receive(local,other.id,Action.TRACK,7,gd),"GD tracking fell through to broken receiver");
  check(other.state==7 && local.state==0,"remote combat state overwrote local state");
  check(PacketCodec.lastPredicate==Action.TRACK.pred,"tracking field filter lost");
  receive(local,local.id,Action.CLIENT,3,gd);
  check(local.state==3 && other.state==7,"owner update corrupted tracked player");
  receive(other,local.id,Action.TRACK,9,gd);
  check(local.state==9 && other.state==7,"reverse player synchronization failed");
  check(receive(local,UUID.randomUUID(),Action.TRACK,12,gd),"untracked GD packet fell back to local state");
  check(local.state==9 && other.state==7,"missing target corrupted a player");
  check(!receive(local,other.id,Action.TRACK,99,"another_mod:data"),"unrelated attachment intercepted");
  check(local.state==9 && other.state==7,"unrelated attachment wrote GD data");
  check(receive(null,other.id,Action.TRACK,99,gd),"disconnected GD packet fell through");
  System.out.println("PASS: tracked player UUID routing, owner isolation, field filters, missing targets and unrelated attachments");
 }
}""",
}


def main():
    repo = Path(__file__).resolve().parents[1]
    with tempfile.TemporaryDirectory(prefix="gd-graze-sync-") as directory:
        root = Path(directory)
        files = []
        for name, source in SOURCES.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source, encoding="utf-8")
            files.append(str(path))
        files.append(str(repo / "src/main/java/vibe/liteming/gensokyodanmaku/mixin/client/GrazeCapabilitySyncMixin.java"))
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(root), *files], check=True)
        subprocess.run(["java", "-cp", str(root), "CheckGrazeSync"], check=True)


if __name__ == "__main__":
    main()
