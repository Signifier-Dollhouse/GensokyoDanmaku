package vibe.liteming.gensokyodanmaku.content.capability;

import dev.xkmc.l2serial.network.SerialPacketBase;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellProgressSnapshot;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public record PvpDanmakuStatusToClient(
        int entityId,
        boolean active,
        String name,
        int lives,
        int bombs,
        int power,
        int spellHealth,
        int spellMaxHealth,
        int spellElapsedTicks,
        int spellDurationTicks,
        int spellCompletedHealth,
        int[] spellHealthSegments,
        boolean showHud
) implements SerialPacketBase<PvpDanmakuStatusToClient> {

    public static PvpDanmakuStatusToClient status(int id, String name, int life, int bomb, int max1, int max2,
                                                   GrazeCapability.SpellProgressStatus spell, int power) {
        var progress = spell == null ? GrazeCapability.SpellProgressStatus.NONE : spell;
        return new PvpDanmakuStatusToClient(id, true, name == null ? "" : name, life, bomb, power,
                progress.health(), progress.maxHealth(), progress.elapsedTicks(), progress.durationTicks(),
                progress.completedHealth(), progress.healthSegments(), true);
    }

    public static PvpDanmakuStatusToClient clearAll() {
        return new PvpDanmakuStatusToClient(-1, false, "", 0, 0, 0, 0, 0, 0, 0, 0, new int[0], false);
    }

    public static PvpDanmakuStatusToClient spell(Entity entity, SpellRuntime runtime) {
        return spell(entity, runtime, runtime == null ? 0 : runtime.getSpellMaxHealth());
    }

    public static PvpDanmakuStatusToClient spell(Entity entity, SpellRuntime runtime, int currentHealth) {
        SpellProgressSnapshot progress = SpellProgressSnapshot.fromRuntime(runtime, currentHealth);
        return new PvpDanmakuStatusToClient(entity.getId(), true,
                entity.getDisplayName().getString(), 0, 0, 0,
                progress.health(), progress.segmentMaxHealth(), progress.elapsedTicks(),
                progress.durationTicks(), progress.completedHealth(), progress.healthSegments(), false);
    }

    public static PvpDanmakuStatusToClient clear(int entityId) {
        return new PvpDanmakuStatusToClient(entityId, false, "", 0, 0, 0,
                0, 0, 0, 0, 0, new int[0], false);
    }

    @Override
    public void handle(Player player) {
        PvpDanmakuStatusOverlay.update(this);
    }
}
