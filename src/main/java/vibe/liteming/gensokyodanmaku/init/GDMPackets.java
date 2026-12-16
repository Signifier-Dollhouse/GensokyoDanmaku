package vibe.liteming.gensokyodanmaku.init;

import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellCircleDefinitionToClient;
import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellCircleEditorSyncToServer;
import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellCircleStateToClient;
import vibe.liteming.gensokyodanmaku.compat.stg.control.ClassicControlRequestToServer;
import vibe.liteming.gensokyodanmaku.compat.stg.control.ClassicControlSyncToClient;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.content.capability.PvpDanmakuStatusToClient;
import vibe.liteming.gensokyodanmaku.content.spell.client.ActiveSpellHudToClient;
import vibe.liteming.gensokyodanmaku.content.spell.client.SpellCardActivationToClient;
import vibe.liteming.gensokyodanmaku.content.spell.feedback.SpellFeedbackPacket;
import vibe.liteming.gensokyodanmaku.content.spell.preview.OpenSpellPreviewToClient;
import vibe.liteming.gensokyodanmaku.content.spell.preview.SpellEditorSyncToServer;
import vibe.liteming.gensokyodanmaku.content.spell.preview.SpellPreviewChunkToClient;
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
		toClient(vibe.liteming.gensokyodanmaku.content.entity.danmaku.LaserProjectionToClient.class);

		// Preview packets
		toClient(OpenSpellPreviewToClient.class);
		toClient(SpellPreviewChunkToClient.class);
		toServer(SpellEditorSyncToServer.class);

		// SpellCircle packets
		toClient(SpellCircleDefinitionToClient.class);
		toServer(SpellCircleEditorSyncToServer.class);
		toClient(SpellCircleStateToClient.class);

		// Certification packets
		toServer(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteRequestToServer.class);
		toClient(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteToClient.class);
		toServer(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationStartRequestToServer.class);
		toServer(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationAbortRequestToServer.class);
		toClient(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationStateToClient.class);
		toClient(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertifiedSpellRewardToClient.class);
		toServer(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertifiedSpellSnapshotRequestToServer.class);
		toClient(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertifiedSpellSnapshotToClient.class);

		// Append new entries to preserve the IDs of existing packet registrations.
		toClient(vibe.liteming.gensokyodanmaku.content.spell.action.SpellCardPresentationToClient.class);
		toClient(vibe.liteming.gensokyodanmaku.content.spell.action.SpellTitleToClient.class);
		toClient(vibe.liteming.gensokyodanmaku.content.spell.market.OpenSpellMarketToClient.class);
		toClient(vibe.liteming.gensokyodanmaku.content.entity.danmaku.BatchEraseDanmakuToClient.class);
		toClient(vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuMotionToClient.class);
		toClient(vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHintToClient.class);
		toClient(vibe.liteming.gensokyodanmaku.content.effect.BeatenStateToClient.class);
		toClient(vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteErrorToClient.class);
	}

	@SuppressWarnings("unchecked")
	public static PacketHandlerWithConfig build() {
		// v2 correlates certification requests and delivers provider-denominated prices.
		return new PacketHandlerWithConfig(GensokyoDanmaku.MODID, 2, ENTRIES.toArray(Function[]::new));
	}
}
