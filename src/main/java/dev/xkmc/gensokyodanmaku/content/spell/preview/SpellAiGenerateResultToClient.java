package dev.xkmc.gensokyodanmaku.content.spell.preview;

import dev.xkmc.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record SpellAiGenerateResultToClient(int transferId, boolean success, String json, String message,
		int totalChunks, int chunkIndex) implements SerialPacketBase<SpellAiGenerateResultToClient> {

	public SpellAiGenerateResultToClient(int transferId, boolean success, String json, String message) {
		this(transferId, success, json == null ? "" : json, message == null ? "" : message, 1, 0);
	}

	public void sendTo(ServerPlayer player) {
		for (var packet : split()) GensokyoDanmaku.HANDLER.toClientPlayer(packet, player);
	}

	List<SpellAiGenerateResultToClient> split() {
		var jsonParts = splitText(json);
		var messageParts = splitText(message);
		int count = Math.max(jsonParts.size(), messageParts.size());
		if (count <= 1) return List.of(this);
		var packets = new ArrayList<SpellAiGenerateResultToClient>();
		for (int i = 0; i < count; i++) {
			var packet = new SpellAiGenerateResultToClient(transferId, success,
					i < jsonParts.size() ? jsonParts.get(i) : "", i < messageParts.size() ? messageParts.get(i) : "",
					count, i);
			packets.add(packet);
		}
		return packets;
	}

	private static List<String> splitText(String text) {
		if (text == null || text.isEmpty()) return List.of("");
		var out = new ArrayList<String>();
		for (int i = 0; i < text.length(); i += SpellAiGenerateRequestToServer.MAX_CHUNK_CHARS) {
			out.add(text.substring(i, Math.min(text.length(), i + SpellAiGenerateRequestToServer.MAX_CHUNK_CHARS)));
		}
		return out.isEmpty() ? List.of("") : out;
	}

	@Override
	public void handle(Player player) {
		SpellPreviewClientHandler.onAiResult(this);
	}

	public static class Collector {
		private final Map<Integer, Assembly> assemblies = new HashMap<>();
		public synchronized void clear() { assemblies.clear(); }

		public synchronized SpellAiGenerateResultToClient accept(SpellAiGenerateResultToClient packet) {
			if (packet.totalChunks() <= 1) return packet;
			var assembly = assemblies.computeIfAbsent(packet.transferId(), id -> new Assembly(packet.success(), packet.totalChunks()));
			if (assembly.total != packet.totalChunks()) return null;
			if (assembly.jsonParts[packet.chunkIndex()] == null) assembly.received++;
			assembly.jsonParts[packet.chunkIndex()] = packet.json();
			assembly.messageParts[packet.chunkIndex()] = packet.message();
			if (assembly.received < assembly.total) return null;
			assemblies.remove(packet.transferId());
			StringBuilder fullJson = new StringBuilder();
			StringBuilder fullMessage = new StringBuilder();
			for (String part : assembly.jsonParts) fullJson.append(part == null ? "" : part);
			for (String part : assembly.messageParts) fullMessage.append(part == null ? "" : part);
			return new SpellAiGenerateResultToClient(packet.transferId(), assembly.success, fullJson.toString(), fullMessage.toString());
		}

		private static class Assembly {
			final boolean success;
			final int total;
			final String[] jsonParts;
			final String[] messageParts;
			int received;
			Assembly(boolean success, int total) {
				this.success = success;
				this.total = total;
				this.jsonParts = new String[total];
				this.messageParts = new String[total];
			}
		}
	}
}
