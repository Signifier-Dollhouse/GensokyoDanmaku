package vibe.liteming.gensokyodanmaku.client.render.danmaku;

import dev.xkmc.danmakuapi.init.registrate.DanmakuItems;
import dev.xkmc.fastprojectileapi.render.ProjectileRenderHelper;
import net.minecraft.world.item.DyeColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.registrate.GDMBullets;

@EventBusSubscriber(value = Dist.CLIENT, modid = GensokyoDanmaku.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class DanmakuRenderSetup {
	@SubscribeEvent
	public static void colors(RegisterColorHandlersEvent.Item event) {
		for (var shape : GDMBullets.Shape.values())
			for (var color : DyeColor.values())
				event.register((stack, layer) -> layer == 0 ? 0xff000000 | color.getFireworkColor() : 0xffffffff,
						shape.get(color).get());
	}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> {
			// Prewarm the union before sizing the fixed batch queue, regardless of setup listener order.
			for (var type : GDMBullets.values())
				for (var color : DyeColor.values()) BillboardProjectileBatch.prewarm(type.get(color).get());
			for (var type : DanmakuItems.Laser.values())
				for (var color : DyeColor.values()) type.get(color).get().getTypeForRender();
			ProjectileRenderHelper.setup();
		});
	}
}
