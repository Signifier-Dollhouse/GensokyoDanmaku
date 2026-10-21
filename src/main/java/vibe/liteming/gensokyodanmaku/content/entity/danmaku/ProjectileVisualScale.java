package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.RandomSource;
import vibe.liteming.gensokyodanmaku.content.spell.definition.EntityNumberProviderEvaluator;
import vibe.liteming.gensokyodanmaku.content.spell.definition.NumberProvider;

/** YH's projectile-age size function, shared by bullets and laser thickness. */
@SerialClass
public final class ProjectileVisualScale {
	@SerialField private float base = 1;
	@SerialField private CompoundTag function = new CompoundTag();
	private NumberProvider provider;
	private boolean decoded;
	private float current = 1;

	public void configure(float value, NumberProvider expression) {
		base = sanitize(value);
		provider = expression;
		decoded = true;
		function = new CompoundTag();
		if (expression != null) NumberProvider.CODEC.encodeStart(NbtOps.INSTANCE, expression)
				.result().ifPresent(tag -> function.put("expression", tag));
		current = base;
	}

	public float current() { return current; }
	public boolean update(int age, RandomSource random) {
		if (!decoded) {
			decoded = true;
			if (function.contains("expression")) provider = NumberProvider.CODEC
					.parse(NbtOps.INSTANCE, function.get("expression")).result().orElse(null);
		}
		float next = provider == null ? sanitize(base) : sanitize((float)
				EntityNumberProviderEvaluator.get(provider, age, base, random));
		if (Math.abs(next - current) <= 1.0e-4f) return false;
		current = next;
		return true;
	}
	private static float sanitize(float value) {
		return Float.isFinite(value) ? Math.max(0.05f, value) : 1;
	}
}
