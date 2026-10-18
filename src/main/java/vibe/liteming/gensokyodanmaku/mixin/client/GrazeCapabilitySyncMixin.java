package vibe.liteming.gensokyodanmaku.mixin.client;

import dev.xkmc.l2core.capability.player.PlayerCapToClient;
import dev.xkmc.l2serial.serialization.codec.PacketCodec;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

/** L2Core 3.0.8 ignores playerID when applying tracked player capabilities. */
@Mixin(value = PlayerCapToClient.class, remap = false)
public abstract class GrazeCapabilitySyncMixin {

	@Inject(method = "handle(Lnet/minecraft/world/entity/player/Player;)V",
			at = @At("HEAD"), cancellable = true, remap = false)
	private void gd$receiveGrazeState(Player receiver, CallbackInfo ci) {
		if (gd$applyGrazeState((PlayerCapToClient) (Object) this, receiver)) ci.cancel();
	}

	@Unique
	private static boolean gd$applyGrazeState(PlayerCapToClient packet, Player receiver) {
		// Intercept only GD's attachment. Other mods retain their existing handler.
		if (!GensokyoDanmaku.GRAZE.type().id.equals(packet.holderID())) return false;
		if (receiver == null) return true;
		Player target = receiver.level().getPlayerByUUID(packet.playerID());
		// A late packet after untracking must never fall back to the local player.
		if (target != null) {
			PacketCodec.fromBytes(target.level().registryAccess(), packet.data(),
					GrazeCapability.class, GrazeCapability.get(target), packet.action().pred);
			GrazeCapability.get(target).markPlayerSpellStatusReceived(receiver.tickCount);
		}
		return true;
	}
}
