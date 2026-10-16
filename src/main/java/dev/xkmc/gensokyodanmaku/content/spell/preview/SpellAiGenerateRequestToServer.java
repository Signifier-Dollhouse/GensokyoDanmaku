package dev.xkmc.gensokyodanmaku.content.spell.preview;

import dev.xkmc.gensokyodanmaku.compat.llmcore.YhLlmCoreBridge;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public record SpellAiGenerateRequestToServer(String prompt, String operation, String cardType, String currentJson,
		int transferId, int totalChunks, int chunkIndex, String chunk)
		implements SerialPacketBase<SpellAiGenerateRequestToServer> {

	public static final int MAX_CHUNK_CHARS = 28_000;
	private static final Map<String, Assembly> ASSEMBLIES = new ConcurrentHashMap<>();

	public SpellAiGenerateRequestToServer(String prompt, String operation, String cardType, String currentJson) {
		this(prompt, operation, cardType, currentJson, 0, 0, 0, "");
	}

	public static SpellAiGenerateRequestToServer chunk(SpellAiGenerateRequestToServer base,
			int transferId, int chunkIndex, int totalChunks, String chunk) {
		return new SpellAiGenerateRequestToServer(base.prompt(), base.operation(), base.cardType(), "",
				transferId, totalChunks, chunkIndex, chunk);
	}

	@Override
	public void handle(Player player) {
		if (!(player instanceof ServerPlayer sp)) return;
		if (totalChunks > 0) {
			if (chunkIndex < 0 || chunkIndex >= totalChunks || totalChunks > 128) return;
			String key = player.getUUID() + ":" + transferId;
			Assembly assembly = ASSEMBLIES.computeIfAbsent(key, ignored -> new Assembly(prompt, operation, cardType, totalChunks));
			if (assembly.total != totalChunks) return;
			if (assembly.parts[chunkIndex] == null) assembly.received++;
			assembly.parts[chunkIndex] = chunk == null ? "" : chunk;
			if (assembly.received < assembly.total) return;
			ASSEMBLIES.remove(key);
			StringBuilder json = new StringBuilder();
			for (String part : assembly.parts) json.append(part == null ? "" : part);
			executeRequest(sp, transferId, assembly.prompt, assembly.operation, assembly.cardType, json.toString());
			return;
		}
		executeRequest(sp, transferId, prompt, operation, cardType, currentJson);
	}

	private static void executeRequest(ServerPlayer player, int transferId, String prompt, String operation,
			String cardType, String currentJson) {
		if (prompt == null || prompt.isBlank() || prompt.length() > 4000) {
			new SpellAiGenerateResultToClient(transferId, false, "", "Prompt empty or too long").sendTo(player);
			return;
		}
		dev.xkmc.gensokyodanmaku.compat.llmcore.YhLlmCoreBridge.generate(player, prompt, operation, cardType, currentJson)
				.whenComplete((result, error) -> player.server.execute(() -> {
					if (player.hasDisconnected()) return;
					if (error != null) {
						new SpellAiGenerateResultToClient(transferId, false, "", error.getMessage()).sendTo(player);
					} else if (result == null || !result.success()) {
						new SpellAiGenerateResultToClient(transferId, false, "", result == null ? "LLM request failed" : result.error()).sendTo(player);
					} else {
						new SpellAiGenerateResultToClient(transferId, true, result.content(), result.error()).sendTo(player);
					}
				}));
	}

	private static class Assembly {
		final String prompt, operation, cardType;
		final int total;
		final String[] parts;
		int received;
		Assembly(String prompt, String operation, String cardType, int total) {
			this.prompt = prompt;
			this.operation = operation;
			this.cardType = cardType;
			this.total = total;
			this.parts = new String[total];
		}
	}
}
