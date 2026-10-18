package vibe.liteming.gensokyodanmaku.content.spell.preview;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.CustomSpellStorage;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public record SpellEditorSyncToServer(int action, String spellId, String definitionJson, int transferId,
		int totalChunks, int chunkIndex, String chunk) implements SerialPacketBase<SpellEditorSyncToServer> {

	private static final Gson GSON = new Gson();

	public static final int ACTION_SAVE = 0;
	public static final int ACTION_SAVE_AND_REAPPLY = 1;
	public static final int ACTION_IMPORT_MARKET = 2;
	public static final int ACTION_DELETE = 3;

	public SpellEditorSyncToServer(int action, String spellId, String definitionJson) {
		this(action, spellId, definitionJson, 0, 0, 0, "");
	}

	public static SpellEditorSyncToServer chunk(SpellEditorSyncToServer base, int transferId,
			int chunkIndex, int totalChunks, String chunk) {
		return new SpellEditorSyncToServer(base.action(), base.spellId(), "", transferId, totalChunks, chunkIndex, chunk);
	}

	public static SpellEditorSyncToServer save(SpellDefinition definition, boolean reapply) {
		if (definition.hasLegacyTicker()) {
			throw new IllegalArgumentException("Cannot save legacy_ticker spell via JSON: " + definition.id);
		}
		var json = SpellDefinition.CODEC.encodeStart(JsonOps.INSTANCE, definition)
				.getOrThrow();
		return new SpellEditorSyncToServer(reapply ? ACTION_SAVE_AND_REAPPLY : ACTION_SAVE,
				definition.id.toString(), GSON.toJson(json));
	}

	public static SpellEditorSyncToServer importMarket(SpellDefinition definition) {
		if (definition.hasLegacyTicker()) {
			throw new IllegalArgumentException("Cannot import legacy_ticker spell via JSON: " + definition.id);
		}
		var json = SpellDefinition.CODEC.encodeStart(JsonOps.INSTANCE, definition)
				.getOrThrow();
		return new SpellEditorSyncToServer(ACTION_IMPORT_MARKET, definition.id.toString(), GSON.toJson(json));
	}

	public static SpellEditorSyncToServer importMarketRaw(ResourceLocation spellId, String rawJson) {
		if (spellId == null || rawJson == null || rawJson.isBlank()) {
			throw new IllegalArgumentException("Market spell JSON is missing");
		}
		return new SpellEditorSyncToServer(ACTION_IMPORT_MARKET, spellId.toString(), rawJson);
	}

	public static SpellEditorSyncToServer delete(ResourceLocation spellId) {
		return new SpellEditorSyncToServer(ACTION_DELETE, spellId.toString(), "");
	}

	@Override
	public void handle(Player player) {
		if (!(player instanceof ServerPlayer sender)) return;
		sender.getServer().execute(() -> {
			try {
				if (totalChunks > 0) {
					handleChunk(sender);
					return;
				}
				execute(sender, action, spellId, definitionJson);
			} catch (Exception e) {
				String msg = e.getMessage();
				sender.sendSystemMessage(Component.translatable("youkaishomecoming.spell_editor.message.sync_failed",
						msg == null ? e.getClass().getSimpleName() : msg));
			}
		});
	}

	private static final Map<String, Assembly> ASSEMBLIES = new ConcurrentHashMap<>();

	private static final class Assembly {
		final int action;
		final String spellId;
		final int totalChunks;
		final String[] parts;
		int received;

		Assembly(int action, String spellId, int total) {
			this.action = action;
			this.spellId = spellId;
			this.totalChunks = total;
			this.parts = new String[total];
		}
	}

	private void handleChunk(ServerPlayer sender) {
		if (chunkIndex < 0 || chunkIndex >= totalChunks) return;
		String key = sender.getStringUUID() + "#" + transferId;
		Assembly assembly = ASSEMBLIES.computeIfAbsent(key, k -> new Assembly(action, spellId, totalChunks));
		assembly.parts[chunkIndex] = chunk;
		assembly.received++;
		if (assembly.received < assembly.totalChunks) return;
		ASSEMBLIES.remove(key);
		StringBuilder sb = new StringBuilder(assembly.totalChunks * SpellPreviewChunkToClient.MAX_CHUNK_CHARS);
		for (String part : assembly.parts) {
			if (part == null) return;
			sb.append(part);
		}
		execute(sender, assembly.action, assembly.spellId, sb.toString());
	}

	private static void execute(ServerPlayer sender, int act, String idStr, String json) {
		ResourceLocation id = ResourceLocation.tryParse(idStr);
		if (id == null) return;
		if (act == ACTION_DELETE) {
			CustomSpellStorage.deleteSpell(sender.server, id);
			SpellRegistry.unregister(id);
			sender.sendSystemMessage(Component.translatable("youkaishomecoming.spell_editor.message.deleted", id.toString()));
		} else {
			try {
				var parsed = JsonParser.parseString(json);
				SpellDefinition def = SpellDefinition.CODEC.parse(JsonOps.INSTANCE, parsed).getOrThrow();
				SpellRegistry.register(def);
				CustomSpellStorage.saveSpell(sender.server, def);
				bindBlankCardInHand(sender, id);
				sender.sendSystemMessage(Component.translatable("youkaishomecoming.spell_editor.message.saved", id.toString()));
			} catch (Exception e) {
				sender.sendSystemMessage(Component.literal("Failed: " + e.getMessage()));
			}
		}
	}

	private static void bindBlankCardInHand(ServerPlayer sender, ResourceLocation id) {
		for (ItemStack stack : new ItemStack[]{sender.getMainHandItem(), sender.getOffhandItem()}) {
			if (tryBindBlankCard(stack, id)) return;
		}
		for (ItemStack stack : sender.getInventory().items) {
			if (tryBindBlankCard(stack, id)) return;
		}
	}

	private static boolean tryBindBlankCard(ItemStack stack, ResourceLocation id) {
		return stack.getItem() instanceof DynamicSpellItem && DynamicSpellItem.bindCreatedSpellId(stack, id);
	}
}
