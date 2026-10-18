package vibe.liteming.gensokyodanmaku.init.registrate;

import dev.xkmc.l2core.init.reg.registrate.SimpleEntry;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public class YHSounds {

	public static final SimpleEntry<SoundEvent> KOISHI_RING = reg("koishi_ring");
	public static final SimpleEntry<SoundEvent> GRAZE = reg("graze");
	public static final SimpleEntry<SoundEvent> MISS = reg("miss");

	private static SimpleEntry<SoundEvent> reg(String id) {
		ResourceLocation rl = GensokyoDanmaku.loc(id);
		return new SimpleEntry<>(GensokyoDanmaku.REGISTRATE.simple(id, Registries.SOUND_EVENT, () -> SoundEvent.createVariableRangeEvent(rl)));
	}

	public static void register() {
	}

}
