package vibe.liteming.gensokyodanmaku.client.hud;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationState;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationFailReason;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationClientHandler;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = GensokyoDanmaku.MODID, value = Dist.CLIENT)
public final class CertificationHud {

	private CertificationHud() {}

	@SubscribeEvent
	public static void onRenderGui(RenderGuiEvent.Post event) {
		var state = CertificationClientHandler.getMyState();
		if (state == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		GuiGraphics gui = event.getGuiGraphics();
		int width = mc.getWindow().getGuiScaledWidth();
		var font = mc.font;
		if (state.active()) {
			return;
		}
		if (state.state() == CertificationState.SUCCESS) {
			if (!CertificationClientHandler.shouldShowSuccess()) return;
			gui.drawString(font, Component.translatable("youkaishomecoming.cert.hud.success"),
					width / 2 - 46, 6, 0xFF55FF55);
			return;
		}
		if (state.state() == CertificationState.FAILED
				|| state.state() == CertificationState.SYSTEM_ERROR) {
			if (!CertificationClientHandler.shouldShowFailure()) return;
			gui.drawString(font, Component.translatable("youkaishomecoming.cert.hud.failed",
					CertificationFailReason.displayName(state.failReason())),
					width / 2 - 80, 6, 0xFFFF5555);
		}
	}
}
