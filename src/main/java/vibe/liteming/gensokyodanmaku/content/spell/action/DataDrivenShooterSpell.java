package vibe.liteming.gensokyodanmaku.content.spell.action;

import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import vibe.liteming.gensokyodanmaku.content.spell.definition.*;
import vibe.liteming.gensokyodanmaku.content.spell.difficulty.DifficultyModifiers;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntime;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * A SpellCard implementation that executes data-driven SpellActions each tick.
 * Used by SpawnShooterAction to give a ShooterEntity a data-driven behavior.
 * <p>
 * Internally creates a minimal single-phase SpellDefinition + SpellRuntime
 * so that actions have access to phaseTick, variables, etc.
 */
@SerialClass
public class DataDrivenShooterSpell extends SpellCard {

	private static final ResourceLocation SHOOTER_PHASE =
			ResourceLocation.fromNamespaceAndPath("gensokyodanmaku", "shooter/main");
	private static final ResourceLocation SHOOTER_ID =
			ResourceLocation.fromNamespaceAndPath("gensokyodanmaku", "shooter_spell");

	private final List<SpellAction> tickActions;
	private final SpellRuntime runtime;
	private final SpellDefinition definition;
	@Nullable
	private final SpellRuntime parentRuntime;

	@SerialField
	private int tick;

	public DataDrivenShooterSpell(List<SpellAction> tickActions, @Nullable SpellRuntime parentRuntime) {
		this.tickActions = tickActions;
		this.parentRuntime = parentRuntime;
		var phase = new PhaseDefinition(SHOOTER_PHASE,
				List.of(), tickActions, List.of(), List.of(), List.of());
		var display = new SpellDisplay("", "", java.util.Optional.empty(), java.util.Optional.empty());
		this.definition = new SpellDefinition(SHOOTER_ID, display, SpellItemForm.NONE,
				SHOOTER_PHASE, Map.of(SHOOTER_PHASE, phase),
				vibe.liteming.gensokyodanmaku.content.spell.difficulty.DifficultyProfile.DEFAULT);
		this.runtime = new SpellRuntime(definition);
		inheritPlayerPermissions();
	}

	public DataDrivenShooterSpell(List<SpellAction> tickActions) {
		this(tickActions, null);
	}

	/** No-arg constructor for serialization. Will have null tickActions until deserialized. */
	public DataDrivenShooterSpell() {
		this(List.of());
	}

	@Override
	public void tick(CardHolder holder) {
		inheritPlayerPermissions();
		if (parentRuntime != null) {
			// 实时同步/共享父级符卡的最新变量（如跳动的 $x）
			for (var entry : parentRuntime.getVariables().entrySet()) {
				this.runtime.setVariable(entry.getKey(), entry.getValue());
			}
		}
		// Delegate to runtime which handles phaseTick/totalTick increment
		// and executes the onTick actions from the single-phase definition
		runtime.tick(holder);
		tick++;
	}

	private void inheritPlayerPermissions() {
		if (parentRuntime != null && parentRuntime.hasPlayerPermissions()) {
			runtime.setPermissionLevel(parentRuntime.permissionLevel());
		}
	}

	@Override
	public void reset() {
		tick = 0;
		runtime.reset();
	}
}
