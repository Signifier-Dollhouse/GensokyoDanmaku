package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.xkmc.fastprojectileapi.FastProjectileAPI;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;

public record SpellCircleEditorSyncToServer(int action, String circleId, String componentJson)
		implements SerialPacketBase<SpellCircleEditorSyncToServer> {

	public static final int ACTION_SAVE = 0;
	public static final int ACTION_DELETE = 1;
	private static final Gson GSON = new Gson();

	public SpellCircleEditorSyncToServer(ResourceLocation id, SpellComponent component) {
		this(ACTION_SAVE, id.toString(), serialize(component));
	}

	public static SpellCircleEditorSyncToServer batch(ResourceLocation id, Map<ResourceLocation, SpellComponent> components) {
		JsonObject map = new JsonObject();
		for (var entry : components.entrySet()) {
			entry.getValue().invalidateCache();
			map.add(entry.getKey().toString(), GSON.toJsonTree(entry.getValue()));
		}
		JsonObject root = new JsonObject();
		root.add("map", map);
		return new SpellCircleEditorSyncToServer(ACTION_SAVE, id.toString(), GSON.toJson(root));
	}

	private static String serialize(SpellComponent component) {
		component.invalidateCache();
		return GSON.toJson(component);
	}

	public static SpellCircleEditorSyncToServer delete(ResourceLocation id) {
		return new SpellCircleEditorSyncToServer(ACTION_DELETE, id.toString(), "");
	}

	@Override
	public void handle(Player player) {
		if (!(player instanceof ServerPlayer sp)) return;
		sp.getServer().execute(() -> {
			ResourceLocation id = ResourceLocation.tryParse(circleId);
			if (id == null) return;
			try {
				if (action == ACTION_DELETE) {
					vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.SPELL.getMerged().map.remove(id.toString());
					CustomSpellCircleStorage.deleteCircle(sp.server, id);
					GensokyoDanmaku.HANDLER.toAllClient(SpellCircleDefinitionToClient.delete(id));
					sp.displayClientMessage(Component.translatable("gensokyo_danmaku.spell_circle.deleted", id.toString()), false);
				} else {
					JsonElement json = JsonParser.parseString(componentJson);
					if (json.isJsonObject() && json.getAsJsonObject().has("map")) {
						JsonObject map = json.getAsJsonObject().getAsJsonObject("map");
						for (var entry : map.entrySet()) {
							ResourceLocation cId = ResourceLocation.tryParse(entry.getKey());
							if (cId != null) {
								SpellComponent comp = GSON.fromJson(entry.getValue(), SpellComponent.class);
								if (comp != null) {
									comp.invalidateCache();
									vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.SPELL.getMerged().map.put(cId.toString(), comp);
									CustomSpellCircleStorage.saveCircle(sp.server, cId, comp);
									GensokyoDanmaku.HANDLER.toAllClient(new SpellCircleDefinitionToClient(cId, comp));
								}
							}
						}
					} else {
						SpellComponent component = GSON.fromJson(componentJson, SpellComponent.class);
						if (component != null) {
							component.invalidateCache();
							vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.SPELL.getMerged().map.put(id.toString(), component);
							CustomSpellCircleStorage.saveCircle(sp.server, id, component);
							GensokyoDanmaku.HANDLER.toAllClient(new SpellCircleDefinitionToClient(id, component));
						}
					}
					sp.displayClientMessage(Component.translatable("gensokyo_danmaku.spell_circle.saved", id.toString()), false);
				}
			} catch (Exception e) {
				sp.displayClientMessage(Component.literal("Failed: " + e.getMessage()), false);
			}
		});
	}
}
