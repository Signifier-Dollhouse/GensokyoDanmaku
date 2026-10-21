package vibe.liteming.gensokyodanmaku.content.capability;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.LayeredDraw;

import java.util.LinkedHashMap;
import java.util.Map;

public class PvpDanmakuStatusOverlay implements LayeredDraw.Layer {

	private static final int SHARD = 5;
	private static final int MIN_ENTRY_WIDTH = 64;
	private static final int ICON_TEXT_GAP = 4;
	private static final int RESOURCE_GAP = 14;
	private static final int EXPIRE_MS = 1500;

	private static final Map<Integer, Status> STATUS = new LinkedHashMap<>();
	private static net.minecraft.client.multiplayer.ClientLevel statusLevel;

	private static void checkLevel() {
		var level = Minecraft.getInstance().level;
		if (statusLevel != level) {
			STATUS.clear();
			statusLevel = level;
		}
	}

	public static void update(PvpDanmakuStatusToClient packet) {
		checkLevel();
		if (!packet.active()) {
			if (packet.entityId() < 0) {
				// Ending this player's PvP session must not erase nearby mob spell rings.
				STATUS.values().removeIf(Status::showHud);
			} else {
				STATUS.remove(packet.entityId());
			}
			return;
		}
		STATUS.put(packet.entityId(), new Status(
				packet.name(),
				Math.max(0, packet.lives()),
				Math.max(0, packet.bombs()),
				Math.max(0, packet.lives()),
				Math.max(0, packet.bombs()),
				Math.max(0, packet.power()),
				new SpellProgress(packet.spellHealth(), packet.spellMaxHealth(), packet.spellElapsedTicks(),
						packet.spellDurationTicks(), packet.spellCompletedHealth(), packet.spellHealthSegments(), clientTick()),
				packet.showHud(), Util.getMillis()
		));
	}

	public record SpellProgress(int health, int maxHealth, int elapsedTicks, int durationTicks,
			int completedHealth, int[] healthSegments, int receivedTick) {
		public SpellProgress {
			healthSegments = healthSegments == null ? new int[0] : healthSegments.clone();
		}

		@Override
		public int[] healthSegments() {
			return healthSegments.clone();
		}

		public boolean active() {
			return healthSegments.length > 0 || maxHealth > 0 || durationTicks > 0;
		}
	}

	private static int clientTick() {
		var player = Minecraft.getInstance().player;
		return player == null ? 0 : player.tickCount;
	}

	@org.jetbrains.annotations.Nullable
	public static SpellProgress spellProgress(int entityId) {
		checkLevel();
		Status status = STATUS.get(entityId);
		return status == null || !status.spell().active() ? null : status.spell();
	}

	@Override
	public void render(GuiGraphics g, DeltaTracker deltaTracker) {
		checkLevel();
		var minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			STATUS.clear();
			return;
		}
		STATUS.entrySet().removeIf(entry -> minecraft.level.getEntity(entry.getKey()) == null);
		if (minecraft.screen != null) return;
		var font = Minecraft.getInstance().font;
		long now = Util.getMillis();
		int x = 10;
		int y = 10;
		for (var status : STATUS.values()) {
			if (!status.showHud || now - status.time > EXPIRE_MS) continue;
			String name = status.name.isBlank() ? "" : status.name + "  ";
			String life = name + "Life: " + resourceCount(status.life);
			String bomb = "Bomb: " + resourceCount(status.bomb);
			String power = "Power: " + String.format(java.util.Locale.ROOT, "%.2f", status.power / 100.0);
			int bombWidth = font.width(bomb) + PowerInfoOverlay.ICON_SIZE + ICON_TEXT_GAP;
			int lifeWidth = font.width(life) + PowerInfoOverlay.ICON_SIZE + ICON_TEXT_GAP;
			int powerWidth = font.width(power);
			int rowWidth = bombWidth + RESOURCE_GAP + lifeWidth + RESOURCE_GAP + powerWidth;
			int entryWidth = Math.max(MIN_ENTRY_WIDTH, rowWidth);
			int rowX = x + (entryWidth - rowWidth) / 2;
			int rowY = y + 10;
			PowerInfoOverlay.renderBombIcon(g, rowX, rowY);
			g.drawString(font, bomb, rowX + PowerInfoOverlay.ICON_SIZE + ICON_TEXT_GAP, rowY, 0xFFFFFFFF, true);
			rowX += bombWidth + RESOURCE_GAP;
			PowerInfoOverlay.renderLifeIcon(g, rowX, rowY);
			g.drawString(font, life, rowX + PowerInfoOverlay.ICON_SIZE + ICON_TEXT_GAP, rowY, 0xFFFFFFFF, true);
			rowX += lifeWidth + RESOURCE_GAP;
			g.drawString(font, power, rowX, rowY, 0xFFFFFFFF, true);
			y += 24;
		}
	}

	private static int resourceCount(int value) {
		return Math.max(0, value / SHARD);
	}

	private record Status(String name, int life, int bomb, int maxLife, int maxBomb, int power,
						  SpellProgress spell, boolean showHud, long time) {
	}
}
