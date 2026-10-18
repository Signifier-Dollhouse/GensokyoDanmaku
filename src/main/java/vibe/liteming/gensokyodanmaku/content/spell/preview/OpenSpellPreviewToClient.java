package vibe.liteming.gensokyodanmaku.content.spell.preview;

import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record OpenSpellPreviewToClient(boolean draft, String spellId, String definitionJson)
		implements SerialPacketBase<OpenSpellPreviewToClient> {

	public static OpenSpellPreviewToClient draftEditor() {
		return new OpenSpellPreviewToClient(true, "", "");
	}

	public static void sendPreview(ServerPlayer player, SpellDefinition definition) {
		if (definition.hasLegacyTicker()) {
			String id = definition.id != null ? definition.id.toString() : "";
			GensokyoDanmaku.HANDLER.toClientPlayer(
					new OpenSpellPreviewToClient(false, id, ""), player);
			return;
		}
		SpellPreviewChunkToClient.sendOpenPreview(player, definition);
	}

	@Override
	public void handle(Player player) {
		SpellPreviewClientHandler.open(this);
	}
}
