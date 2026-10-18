package vibe.liteming.gensokyodanmaku.mixin;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Curtain bots have no client or negotiated channels to receive mod payloads. */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class CurtainFakeConnectionMixin {

	@Shadow @Final protected Connection connection;

	@Unique
	private static final ClassValue<Boolean> gd$curtainSink = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> type) {
			for (Class<?> current = type; current != null; current = current.getSuperclass()) {
				if (current.getName().equals("dev.dubhe.curtain.features.player.patches.FakeClientConnection")) return true;
			}
			return false;
		}
	};

	@Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
			at = @At("HEAD"), cancellable = true)
	private void gd$skipPayloadToCurtainBot(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
		// NeoForge validates before dispatching to Curtain's packet sink. Drop only
		// mod payload packets to that sink, including login/reload/tracking broadcasts.
		// Vanilla packets and all real client connections retain the original path.
		if (packet instanceof ClientboundCustomPayloadPacket custom
				&& gd$curtainSink.get(connection.getClass())
				&& !"minecraft".equals(custom.payload().type().id().getNamespace())) ci.cancel();
	}
}
