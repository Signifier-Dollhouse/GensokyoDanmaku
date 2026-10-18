package vibe.liteming.gensokyodanmaku.content.spell.action;

import dev.xkmc.l2serial.network.SerialPacketBase;
import vibe.liteming.gensokyodanmaku.content.spell.client.SpellCardPresentationClient;
import net.minecraft.world.entity.player.Player;

public record SpellCardPresentationToClient(
	int entityId,
	String spellId,
	long startedAt,
	int holdTicks,
	int throwTicks,
	int floatTicks,
	boolean rightHand,
	double offsetRight,
	double offsetUp,
	double offsetForward,
	double heldScale,
	double displayScale,
	long sequence
) implements SerialPacketBase<SpellCardPresentationToClient> {

	@Override
	public void handle(Player player) {
		SpellCardPresentationClient.accept(entityId, spellId, startedAt,
				holdTicks, throwTicks, floatTicks, rightHand,
				offsetRight, offsetUp, offsetForward, heldScale, displayScale, sequence);
	}

	public static SpellCardPresentationToClient clear(int entityId, long startedAt, long sequence) {
		return new SpellCardPresentationToClient(entityId, "", startedAt, 0, 0, 0, false, 0, 0, 0, 0, 0, sequence);
	}
}