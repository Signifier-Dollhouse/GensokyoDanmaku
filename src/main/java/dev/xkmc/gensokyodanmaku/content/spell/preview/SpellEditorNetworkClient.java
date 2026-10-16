package dev.xkmc.gensokyodanmaku.content.spell.preview;
import dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard;

import dev.xkmc.gensokyodanmaku.content.spell.definition.SpellDefinition;
import dev.xkmc.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import dev.xkmc.gensokyodanmaku.content.spell.definition.SpellCardType;

import java.util.function.Supplier;

public class SpellEditorNetworkClient {
	private static final java.util.concurrent.atomic.AtomicInteger AI_REQUEST_IDS = new java.util.concurrent.atomic.AtomicInteger();

	public static boolean save(SpellDefinition definition) {
		return trySend(definition, () -> SpellEditorSyncToServer.save(definition, false));
	}

	public static boolean saveAndReapply(SpellDefinition definition) {
		return trySend(definition, () -> SpellEditorSyncToServer.save(definition, true));
	}

	public static boolean importMarket(SpellDefinition definition) {
		return trySend(definition, () -> SpellEditorSyncToServer.importMarket(definition));
	}

	public static boolean importMarketRaw(ResourceLocation spellId, String rawJson) {
		try {
			sendChunked(SpellEditorSyncToServer.importMarketRaw(spellId, rawJson));
			return true;
		} catch (RuntimeException e) {
			GensokyoDanmaku.LOGGER.error("Failed to encode downloaded market spell {}", spellId, e);
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) {
				mc.player.displayClientMessage(Component.translatable(
						"youkaishomecoming.spell_editor.error.encode_failed"), false);
			}
			return false;
		}
	}

	public static void delete(ResourceLocation spellId) {
		GensokyoDanmaku.HANDLER.toServer(SpellEditorSyncToServer.delete(spellId));
	}

	public static void requestAi(SpellPreviewScreen parent, String prompt, String operation,
			SpellCardType cardType) {
		String json = parent.currentJsonForAi();
		SpellAiGenerateRequestToServer base = new SpellAiGenerateRequestToServer(prompt, operation,
				cardType == null ? "normal" : cardType.getSerializedName(), json);
		int transferId = AI_REQUEST_IDS.incrementAndGet();
		base = new SpellAiGenerateRequestToServer(base.prompt(), base.operation(), base.cardType(), base.currentJson(), transferId, 0, 0, "");
		SpellPreviewClientHandler.rememberAiRequest(transferId, operation, json);
		if (json.length() <= SpellAiGenerateRequestToServer.MAX_CHUNK_CHARS) {
			GensokyoDanmaku.HANDLER.toServer(base);
			return;
		}
		int total = (json.length() + SpellAiGenerateRequestToServer.MAX_CHUNK_CHARS - 1)
				/ SpellAiGenerateRequestToServer.MAX_CHUNK_CHARS;
		for (int i = 0; i < total; i++) {
			int from = i * SpellAiGenerateRequestToServer.MAX_CHUNK_CHARS;
			int to = Math.min(json.length(), from + SpellAiGenerateRequestToServer.MAX_CHUNK_CHARS);
			GensokyoDanmaku.HANDLER.toServer(SpellAiGenerateRequestToServer.chunk(base, transferId,
					i, total, json.substring(from, to)));
		}
	}

	/**
	 * Send an editor packet, splitting the definition into UTF-safe chunks when it
	 * exceeds the {@code writeUtf} limit (32767 chars). The server reassembles the
	 * chunks keyed by (player, transferId) before executing the action.
	 */
	private static void sendChunked(SpellEditorSyncToServer packet) {
		String json = packet.definitionJson();
		if (json.length() <= SpellPreviewChunkToClient.MAX_CHUNK_CHARS) {
			GensokyoDanmaku.HANDLER.toServer(packet);
			return;
		}
		int transferId = (packet.spellId().hashCode() ^ json.hashCode() ^ (int) System.nanoTime()) & 0x7fff_ffff;
		int total = (json.length() + SpellPreviewChunkToClient.MAX_CHUNK_CHARS - 1)
				/ SpellPreviewChunkToClient.MAX_CHUNK_CHARS;
		for (int i = 0; i < total; i++) {
			int from = i * SpellPreviewChunkToClient.MAX_CHUNK_CHARS;
			int to = Math.min(json.length(), from + SpellPreviewChunkToClient.MAX_CHUNK_CHARS);
			GensokyoDanmaku.HANDLER.toServer(
					SpellEditorSyncToServer.chunk(packet, transferId, i, total, json.substring(from, to)));
		}
		GensokyoDanmaku.LOGGER.info("[SpellEditor] sent {} in {} chunks ({} chars)",
				packet.spellId(), total, json.length());
	}

	private static boolean trySend(SpellDefinition definition,
								   Supplier<SpellEditorSyncToServer> packetFactory) {
		try {
			sendChunked(packetFactory.get());
			return true;
		} catch (RuntimeException e) {
			GensokyoDanmaku.LOGGER.error("Failed to encode spell editor update for {}",
					definition.id, e);
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) {
				String key = definition.hasLegacyTicker()
						? "youkaishomecoming.spell_editor.error.legacy_ticker"
						: "youkaishomecoming.spell_editor.error.encode_failed";
				mc.player.displayClientMessage(Component.translatable(key), false);
			}
			return false;
		}
	}

}
