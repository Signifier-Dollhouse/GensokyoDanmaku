package vibe.liteming.gensokyodanmaku.events;

import vibe.liteming.gensokyodanmaku.compat.stg.control.ClassicControlClient;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.content.capability.AutoDodgeStatusOverlay;
import vibe.liteming.gensokyodanmaku.content.capability.PowerInfoOverlay;
import vibe.liteming.gensokyodanmaku.content.capability.PvpDanmakuStatusOverlay;
import vibe.liteming.gensokyodanmaku.content.client.DanmakuItemDeco;
import vibe.liteming.gensokyodanmaku.content.spell.client.CameraShakeManager;
import vibe.liteming.gensokyodanmaku.content.spell.client.ActiveSpellHudOverlay;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.registrate.GDMItems;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationClientHandler;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@OnlyIn(Dist.CLIENT)
public class ClientEventHandlers {

	@EventBusSubscriber(modid = GensokyoDanmaku.MODID, value = Dist.CLIENT)
	public static class ForgeBusEvents {

		@SubscribeEvent
		public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
			CertificationClientHandler.clear();
		}

		@SubscribeEvent
		public static void onClientTick(ClientTickEvent.Post event) {
			ClassicControlClient.tick();
			if (Minecraft.getInstance().level == null) {
				CameraShakeManager.clear();
			} else {
				CameraShakeManager.tick();
			}
		}

		@SubscribeEvent
		public static void onKeyInput(InputEvent.Key event) {
			ClassicControlClient.handleKey(event);
		}

		@SubscribeEvent
		public static void onMovementInput(MovementInputUpdateEvent event) {
			ClassicControlClient.applyMovement(event);
		}

		@SubscribeEvent
		public static void onItemTooltip(ItemTooltipEvent event) {
			if (GrazeHelper.isManualCombatMode() && GrazeHelper.isSpellStack(event.getItemStack())) {
				event.getToolTip().add(ClassicControlClient.combatToggleHint());
			}
		}
	}

	@EventBusSubscriber(modid = GensokyoDanmaku.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
	public static class ModBusEvents {

		@SubscribeEvent
		public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
			ClassicControlClient.registerKeyMappings(event);
		}

		@SubscribeEvent
		public static void registerItemDecorations(RegisterItemDecorationsEvent event) {
			DanmakuItemDeco deco = new DanmakuItemDeco();
			if (GDMItems.DYNAMIC_SPELL != null && GDMItems.DYNAMIC_SPELL.get() != null) {
				event.register(GDMItems.DYNAMIC_SPELL.get(), deco);
			}
		}

		@SubscribeEvent
		public static void registerGuiLayers(RegisterGuiLayersEvent event) {
			event.registerAbove(VanillaGuiLayers.CROSSHAIR,
				GensokyoDanmaku.loc("power_info"), new PowerInfoOverlay());
			event.registerAbove(VanillaGuiLayers.HOTBAR,
				GensokyoDanmaku.loc("auto_dodge_status"), new AutoDodgeStatusOverlay());
			event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY,
				GensokyoDanmaku.loc("pvp_danmaku_status"), new PvpDanmakuStatusOverlay());
			event.registerAbove(VanillaGuiLayers.EFFECTS,
				GensokyoDanmaku.loc("active_spell_hud"), new ActiveSpellHudOverlay());
		}
	}
}
