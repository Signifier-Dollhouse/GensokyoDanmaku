package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationQuote;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationService;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CertificationQuoteRequestHandler {
	private static final Logger LOGGER = LoggerFactory.getLogger("GensokyoDanmaku/CertificationQuote");

	private CertificationQuoteRequestHandler() {}

	public static void accept(ServerPlayer player, String spellId) {
		try {
			if (spellId == null || spellId.isEmpty()) {
				player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(YHLangData.CERT_QUOTE_MISSING_SPELL_ID.get()), false);
				return;
			}
			ResourceLocation loc = ResourceLocation.tryParse(spellId);
			SpellDefinition def = loc == null ? null : SpellRegistry.get(loc);
			if (def == null) {
				player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(YHLangData.CERT_QUOTE_UNKNOWN_DEFINITION.get()), false);
				return;
			}
			accept(player, def);
		} catch (Exception e) {
			LOGGER.error("Failed to quote spell {}", spellId, e);
			player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(YHLangData.CERT_QUOTE_INTERNAL_ERROR.get()), false);
		}
	}

	public static void accept(ServerPlayer player, SpellDefinition definition) {
		CertificationQuote quote = CertificationService.quote(player, definition);
		CertificationManager.INSTANCE.setQuote(player, quote, definition);
		GensokyoDanmaku.HANDLER.toClientPlayer(new CertificationQuoteToClient(quote), player);
	}
}
