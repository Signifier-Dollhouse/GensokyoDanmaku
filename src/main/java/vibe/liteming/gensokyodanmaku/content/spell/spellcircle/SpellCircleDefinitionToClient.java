package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;

import com.google.gson.Gson;
import dev.xkmc.fastprojectileapi.FastProjectileAPI;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public record SpellCircleDefinitionToClient(String circleId, String componentJson, boolean deleted)
		implements SerialPacketBase<SpellCircleDefinitionToClient> {

	private static final Gson GSON = new Gson();

	public SpellCircleDefinitionToClient(ResourceLocation id, SpellComponent component) {
		this(id.toString(), serialize(component), false);
	}

	private static String serialize(SpellComponent component) {
		component.invalidateCache();
		return GSON.toJson(component);
	}

	public static SpellCircleDefinitionToClient delete(ResourceLocation id) {
		return new SpellCircleDefinitionToClient(id.toString(), "", true);
	}

	@Override
	public void handle(Player player) {
		Minecraft.getInstance().execute(() -> {
			try {
				ResourceLocation id = ResourceLocation.tryParse(circleId);
				if (id == null) return;
				if (deleted) {
					vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.SPELL.getMerged().map.remove(id.toString());
				} else {
					SpellComponent component = GSON.fromJson(componentJson, SpellComponent.class);
					if (component != null) {
						component.invalidateCache();
						vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.SPELL.getMerged().map.put(id.toString(), component);
					}
				}
			} catch (Exception ignored) {
			}
		});
	}
}
