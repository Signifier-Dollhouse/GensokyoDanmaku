"""Exercise the real compatibility injection with simulated packet validation.
Does not start Minecraft, Curtain or the Mixin transformer.
"""
from pathlib import Path
import subprocess
import tempfile

SOURCES = {
    "net/minecraft/network/Connection.java": "package net.minecraft.network; public class Connection {}",
    "net/minecraft/network/PacketSendListener.java": "package net.minecraft.network; public interface PacketSendListener {}",
    "net/minecraft/network/protocol/Packet.java": "package net.minecraft.network.protocol; public interface Packet<T> {}",
    "net/minecraft/network/protocol/common/ClientboundCustomPayloadPacket.java": """package net.minecraft.network.protocol.common;
public record ClientboundCustomPayloadPacket(boolean negotiated,String namespace) implements net.minecraft.network.protocol.Packet<Object> {
public ClientboundCustomPayloadPacket(boolean negotiated){this(negotiated,"l2core");}
public ClientboundCustomPayloadPacket payload(){return this;}public ClientboundCustomPayloadPacket type(){return this;}
public ClientboundCustomPayloadPacket id(){return this;}public String getNamespace(){return namespace;}
}""",
    "net/minecraft/server/network/ServerCommonPacketListenerImpl.java": "package net.minecraft.server.network; public class ServerCommonPacketListenerImpl {}",
    "dev/dubhe/curtain/features/player/patches/FakeClientConnection.java": """package dev.dubhe.curtain.features.player.patches;
public class FakeClientConnection extends net.minecraft.network.Connection {}""",
    "org/spongepowered/asm/mixin/Mixin.java": "package org.spongepowered.asm.mixin; public @interface Mixin {Class<?> value();}",
    "org/spongepowered/asm/mixin/Shadow.java": "package org.spongepowered.asm.mixin; public @interface Shadow {}",
    "org/spongepowered/asm/mixin/Final.java": "package org.spongepowered.asm.mixin; public @interface Final {}",
    "org/spongepowered/asm/mixin/Unique.java": "package org.spongepowered.asm.mixin; public @interface Unique {}",
    "org/spongepowered/asm/mixin/injection/At.java": "package org.spongepowered.asm.mixin.injection; public @interface At {String value();}",
    "org/spongepowered/asm/mixin/injection/Inject.java": """package org.spongepowered.asm.mixin.injection;
public @interface Inject {String method(); At at(); boolean cancellable();}""",
    "org/spongepowered/asm/mixin/injection/callback/CallbackInfo.java": """package org.spongepowered.asm.mixin.injection.callback;
public class CallbackInfo { public boolean cancelled; public void cancel(){cancelled=true;} }""",
    "CheckCurtain.java": """import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vibe.liteming.gensokyodanmaku.mixin.CurtainFakeConnectionMixin;
public class CheckCurtain extends CurtainFakeConnectionMixin {
static java.lang.reflect.Method injection;
static int delivered;
static class VanillaPacket implements Packet<Object> {}
static class DerivedFake extends dev.dubhe.curtain.features.player.patches.FakeClientConnection {}
static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
static boolean send(Connection connection,Packet<?> packet)throws Exception{
var probe=new CheckCurtain();probe.connection=connection;var callback=new CallbackInfo();
injection.invoke(probe,packet,null,callback);
if(callback.cancelled)return false;
// Equivalent ordering to the NeoForge guard before Connection.send.
if(packet instanceof ClientboundCustomPayloadPacket custom && !custom.negotiated())
 throw new UnsupportedOperationException("Payload may not be sent to the client");
delivered++;return true;
}
public static void main(String[]args)throws Exception{
injection=CurtainFakeConnectionMixin.class.getDeclaredMethod("gd$skipPayloadToCurtainBot",Packet.class,PacketSendListener.class,CallbackInfo.class);
injection.setAccessible(true);
var bot=new dev.dubhe.curtain.features.player.patches.FakeClientConnection();
check(!send(bot,new ClientboundCustomPayloadPacket(false)),"bot login config still reaches validation");
check(!send(new DerivedFake(),new ClientboundCustomPayloadPacket(false)),"bot subclass not recognized");
check(!send(bot,new ClientboundCustomPayloadPacket(true)),"sink payload unexpectedly sent");
check(send(bot,new VanillaPacket()),"vanilla bot packet was intercepted");
check(send(bot,new ClientboundCustomPayloadPacket(true,"minecraft")),"vanilla custom payload was intercepted");
var real=new Connection();
check(send(real,new ClientboundCustomPayloadPacket(true)),"real negotiated payload lost");
check(send(real,new VanillaPacket()),"real vanilla packet lost");
try{send(real,new ClientboundCustomPayloadPacket(false));throw new AssertionError("real missing channel was hidden");}
catch(UnsupportedOperationException expected){}
for(int i=0;i<5;i++){
check(!send(bot,new ClientboundCustomPayloadPacket(false)),"reload/tracking bot payload not dropped");
check(send(real,new ClientboundCustomPayloadPacket(true)),"bot blocked real broadcast recipient");
}
check(delivered==9,"unexpected delivery count");
System.out.println("PASS: bot login/reload/tracking payloads dropped; subclasses recognized; vanilla packets and real-client validation preserved");
}}
""",
}


def main():
    repo = Path(__file__).resolve().parents[1]
    with tempfile.TemporaryDirectory(prefix="gd-curtain-") as directory:
        root = Path(directory)
        files = []
        for name, source in SOURCES.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source, encoding="utf-8")
            files.append(str(path))
        files.append(str(repo / "src/main/java/vibe/liteming/gensokyodanmaku/mixin/CurtainFakeConnectionMixin.java"))
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(root / "classes"), *files], check=True)
        subprocess.run(["java", "-cp", str(root / "classes"), "CheckCurtain"], check=True)


if __name__ == "__main__":
    main()
