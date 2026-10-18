package vibe.liteming.gensokyodanmaku.content.spell.preview;

import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record SpellPreviewChunkToClient(String spellId, int transferId, int chunkIndex, int totalChunks, String chunk)
		implements SerialPacketBase<SpellPreviewChunkToClient> {

	public static final int MAX_CHUNK_CHARS = 28_000;

	public static void sendOpenPreview(ServerPlayer player, SpellDefinition definition) {
		if (definition.hasLegacyTicker()) {
			OpenSpellPreviewToClient.sendPreview(player, definition);
			return;
		}
		String id = definition.id != null ? definition.id.toString() : "";
		String body;
		try {
			var json = SpellDefinition.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, definition)
					.getOrThrow();
			body = new com.google.gson.Gson().toJson(json);
		} catch (Exception e) {
			GensokyoDanmaku.LOGGER.error("[SpellPreview] encode failed for {}", id, e);
			return;
		}
		int transferId = (id.hashCode() ^ body.hashCode() ^ (int) System.nanoTime()) & 0x7fff_ffff;
		int total = Math.max(1, (body.length() + MAX_CHUNK_CHARS - 1) / MAX_CHUNK_CHARS);
		for (int i = 0; i < total; i++) {
			int from = i * MAX_CHUNK_CHARS;
			int to = Math.min(body.length(), from + MAX_CHUNK_CHARS);
			String part = body.substring(from, to);
			GensokyoDanmaku.HANDLER.toClientPlayer(
					new SpellPreviewChunkToClient(id, transferId, i, total, part), player);
		}
		if (total > 1) {
			GensokyoDanmaku.LOGGER.info("[SpellPreview] sent {} in {} chunks ({} chars) to {}",
					id, total, body.length(), player.getGameProfile().getName());
		}
	}

	@Override
	public void handle(Player player) {
		SpellPreviewClientHandler.onChunk(this);
	}
}
