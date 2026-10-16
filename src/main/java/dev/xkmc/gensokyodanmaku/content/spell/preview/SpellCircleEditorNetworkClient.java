package dev.xkmc.gensokyodanmaku.content.spell.preview;

import dev.xkmc.gensokyodanmaku.content.spell.spellcircle.SpellCircleEditorSyncToServer;
import dev.xkmc.gensokyodanmaku.content.spell.spellcircle.SpellComponent;
import dev.xkmc.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

public class SpellCircleEditorNetworkClient {

	public static void save(ResourceLocation id, SpellComponent component) {
		GensokyoDanmaku.HANDLER.toServer(new SpellCircleEditorSyncToServer(id, component));
	}

	public static void save(ResourceLocation id, Map<ResourceLocation, SpellComponent> components) {
		GensokyoDanmaku.HANDLER.toServer(SpellCircleEditorSyncToServer.batch(id, components));
	}

	public static void delete(ResourceLocation id) {
		GensokyoDanmaku.HANDLER.toServer(SpellCircleEditorSyncToServer.delete(id));
	}

}
