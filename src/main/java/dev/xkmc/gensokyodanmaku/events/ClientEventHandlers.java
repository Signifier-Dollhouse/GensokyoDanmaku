package dev.xkmc.gensokyodanmaku.events;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xkmc.gensokyodanmaku.compat.stg.control.ClassicControlClient;
import dev.xkmc.gensokyodanmaku.content.capability.GrazeCapability;
import dev.xkmc.gensokyodanmaku.content.capability.GrazeHelper;
import dev.xkmc.gensokyodanmaku.content.spell.client.CameraShakeManager;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(value = Dist.CLIENT)
public class ClientEventHandlers {

	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event) {
		ClassicControlClient.tick();
		if (Minecraft.getInstance().level == null) {
			CameraShakeManager.clear();
		} else {
			CameraShakeManager.tick();
		}
	}

	// CameraShakeManager has its own @SubscribeEvent on ComputeCameraAngles

	@SubscribeEvent
	public static void onItemTooltip(ItemTooltipEvent event) {
		if (GrazeHelper.isManualCombatMode() && GrazeHelper.isSpellStack(event.getItemStack())) {
			event.getToolTip().add(ClassicControlClient.combatToggleHint());
		}
	}
}
