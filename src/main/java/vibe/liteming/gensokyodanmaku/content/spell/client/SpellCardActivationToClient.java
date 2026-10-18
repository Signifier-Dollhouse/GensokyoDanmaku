package vibe.liteming.gensokyodanmaku.content.spell.client;

import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public record SpellCardActivationToClient(ItemStack stack) implements SerialPacketBase<SpellCardActivationToClient> {

	@Override
	public void handle(Player player) {
		if (stack != null && !stack.isEmpty()) {
			triggerActivationEffect(stack);
		}
	}

	@OnlyIn(Dist.CLIENT)
	private static void triggerActivationEffect(ItemStack stack) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gameRenderer != null && YHModConfig.CLIENT.spellCardTotemAnimation.get()) {
			mc.gameRenderer.displayItemActivation(stack);
		}
	}
}
