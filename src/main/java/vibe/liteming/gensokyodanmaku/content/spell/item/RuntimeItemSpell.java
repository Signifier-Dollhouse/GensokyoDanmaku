package vibe.liteming.gensokyodanmaku.content.spell.item;

import dev.xkmc.danmakuapi.content.spell.item.ItemSpell;
import vibe.liteming.gensokyodanmaku.content.spell.item.PlayerHolder;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellPermissionService;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * An ItemSpell that drives a SpellRuntime instead of using hand-coded Tickers.
 */
public class RuntimeItemSpell extends ItemSpell {

	private SpellDefinition definition;
	private LivingEntity cachedTarget;
	private final int maxDuration;
	private SpellRuntime runtime;
	private int tickCount;
	private transient final List<SpellRuntime> delayedRuntimes = new ArrayList<>();

	public RuntimeItemSpell(SpellDefinition definition, int maxDuration) {
		this.definition = definition;
		this.maxDuration = maxDuration;
	}

	@Override
	public void start(LivingEntity player, @Nullable LivingEntity target) {
		super.start(player, target);
		this.cachedTarget = target;
		runtime = new SpellRuntime(definition);
		if (player instanceof Player p) {
			runtime.setPermissionLevel(SpellPermissionService.effectiveLevel(p));
		}
		runtime.reset();
		if (maxDuration >= 0) {
			runtime.setDurationOverride(maxDuration);
		}
		tickCount = 0;
		delayedRuntimes.clear();
	}

	@Override
	public boolean tick(LivingEntity player) {
		if (runtime == null) return true;
		if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) return true;
		var target = cachedTarget != null && cachedTarget.isAlive() ? cachedTarget : null;
		holder = new PlayerHolder(sp, dir, this, target);

		SpellRuntime active = runtime;
		if (tickCount < maxDuration) {
			active.tick(holder);
		} else {
			active.tickDelayed(holder);
		}
		if (runtime != active && active.hasPendingHoldActions()) {
			retainDelayedRuntime(active);
		}
		var delayedSnapshot = new ArrayList<>(delayedRuntimes);
		delayedRuntimes.removeAll(delayedSnapshot);
		for (SpellRuntime delayed : delayedSnapshot) {
			delayed.tickDelayed(holder);
			if (delayed.hasPendingHoldActions()) {
				retainDelayedRuntime(delayed);
			}
		}
		tickCount++;

		return tickCount >= maxDuration && !runtime.hasPendingHoldActions() && delayedRuntimes.isEmpty();
	}

	public void clearDanmaku() {
        var cache = ((vibe.liteming.gensokyodanmaku.mixin.ItemSpellCacheAccessor) this).gensokyoDanmaku$getCache();
        // Erasure callbacks can affect gameplay; iterate a snapshot as in the virtual holder.
        var snapshot = List.copyOf(cache);
        cache.clear();
        for (var danmaku : snapshot) danmaku.markErased(false);
    }

	public void switchSpell(SpellDefinition definition, boolean clearScreen) {
		SpellRuntime next = new SpellRuntime(definition);
		if (holder != null && holder.self() instanceof Player player) {
			next.setPermissionLevel(SpellPermissionService.effectiveLevel(player));
		}
		switchSpell(definition, next, clearScreen);
	}

	public void switchSpell(SpellDefinition definition, SpellRuntime nextRuntime, boolean clearScreen) {
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(runtime);
		retainDelayedRuntime(runtime);
		this.definition = definition;
		if (clearScreen) {
			clearDanmaku();
		}
		runtime = nextRuntime;
	}

	private void retainDelayedRuntime(@Nullable SpellRuntime candidate) {
		if (candidate != null && candidate.hasPendingHoldActions()
				&& !delayedRuntimes.contains(candidate)) {
			delayedRuntimes.add(candidate);
		}
	}
}
