package vibe.liteming.gensokyodanmaku.content.spell.preview;

import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.lang.ref.WeakReference;

/** Short feedback drawn above the active screen, including dock and text overlays. */
@EventBusSubscriber(value = Dist.CLIENT, modid = GensokyoDanmaku.MODID)
public final class EditorNotifications {

	private static WeakReference<Screen> owner = new WeakReference<>(null);
	private static Component message;
	private static long expiresAt;
	private static int anchorX, anchorY;

	private EditorNotifications() {
	}

	public static void show(Component text) {
		Minecraft minecraft = Minecraft.getInstance();
		Screen screen = minecraft.screen;
		if (screen == null) {
			if (minecraft.player != null) minecraft.player.displayClientMessage(text, true);
			return;
		}
		owner = new WeakReference<>(screen);
		message = text.copy();
		expiresAt = Util.getMillis() + 1600;
		anchorX = (int) (minecraft.mouseHandler.xpos() * screen.width / minecraft.getWindow().getScreenWidth());
		anchorY = (int) (minecraft.mouseHandler.ypos() * screen.height / minecraft.getWindow().getScreenHeight());
	}

	@SubscribeEvent
	public static void render(ScreenEvent.Render.Post event) {
		if (message == null) return;
		Screen screen = owner.get();
		if (screen == null || Minecraft.getInstance().screen != screen || Util.getMillis() >= expiresAt) {
			message = null;
			owner.clear();
			return;
		}
		if (event.getScreen() != screen) return;
		var graphics = event.getGuiGraphics();
		graphics.pose().pushPose();
		graphics.pose().translate(0, 0, 600);
		graphics.renderTooltip(Minecraft.getInstance().font, message, anchorX, anchorY);
		graphics.pose().popPose();
	}
}
