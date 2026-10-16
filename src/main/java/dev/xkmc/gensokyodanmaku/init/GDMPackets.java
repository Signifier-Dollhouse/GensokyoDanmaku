package dev.xkmc.gensokyodanmaku.init;

import dev.xkmc.gensokyodanmaku.content.spell.spellcircle.SpellCircleDefinitionToClient;
import dev.xkmc.gensokyodanmaku.content.spell.spellcircle.SpellCircleEditorSyncToServer;
import dev.xkmc.gensokyodanmaku.content.spell.spellcircle.SpellCircleStateToClient;
import dev.xkmc.gensokyodanmaku.compat.stg.control.ClassicControlRequestToServer;
import dev.xkmc.gensokyodanmaku.compat.stg.control.ClassicControlSyncToClient;
import dev.xkmc.gensokyodanmaku.content.capability.GrazeHelper;
import dev.xkmc.gensokyodanmaku.content.capability.PvpDanmakuStatusToClient;
import dev.xkmc.gensokyodanmaku.content.spell.client.ActiveSpellHudToClient;
import dev.xkmc.gensokyodanmaku.content.spell.client.SpellCardActivationToClient;
import dev.xkmc.gensokyodanmaku.content.spell.feedback.SpellFeedbackPacket;
import dev.xkmc.gensokyodanmaku.content.spell.preview.OpenSpellPreviewToClient;
import dev.xkmc.gensokyodanmaku.content.spell.preview.SpellAiGenerateRequestToServer;
import dev.xkmc.gensokyodanmaku.content.spell.preview.SpellAiGenerateResultToClient;
import dev.xkmc.gensokyodanmaku.content.spell.preview.SpellEditorSyncToServer;
import dev.xkmc.gensokyodanmaku.content.spell.preview.SpellPreviewChunkToClient;
import dev.xkmc.l2serial.network.PacketHandler;
import dev.xkmc.l2core.serial.config.PacketHandlerWithConfig;
import dev.xkmc.l2serial.network.SerialPacketBase;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class GDMPackets {

	private static final List<Function<PacketHandler, PacketHandler.PacketConfiguration<?>>> ENTRIES = new ArrayList<>();

	private static <T extends Record & SerialPacketBase<T>> void toClient(Class<T> type) {
		ENTRIES.add(e -> e.create(type, PacketHandler.NetDir.PLAY_TO_CLIENT));
	}

	private static <T extends Record & SerialPacketBase<T>> void toServer(Class<T> type) {
		ENTRIES.add(e -> e.create(type, PacketHandler.NetDir.PLAY_TO_SERVER));
	}

	static {
		// Existing packets
		toClient(GrazeHelper.GrazeToClient.class);
		toClient(PvpDanmakuStatusToClient.class);
		toClient(ClassicControlSyncToClient.class);
		toServer(ClassicControlRequestToServer.class);
		toClient(SpellCardActivationToClient.class);
		toClient(SpellFeedbackPacket.class);
		toClient(ActiveSpellHudToClient.class);

		// Preview packets
		toClient(OpenSpellPreviewToClient.class);
		toClient(SpellPreviewChunkToClient.class);
		toClient(SpellAiGenerateResultToClient.class);
		toServer(SpellAiGenerateRequestToServer.class);
		toServer(SpellEditorSyncToServer.class);

		// SpellCircle packets
		toClient(SpellCircleDefinitionToClient.class);
		toServer(SpellCircleEditorSyncToServer.class);
		toClient(SpellCircleStateToClient.class);
	}

	@SuppressWarnings("unchecked")
	public static PacketHandlerWithConfig build() {
		return new PacketHandlerWithConfig(GensokyoDanmaku.MODID, 1, ENTRIES.toArray(Function[]::new));
	}
}
