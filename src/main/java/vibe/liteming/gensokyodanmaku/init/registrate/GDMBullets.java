package vibe.liteming.gensokyodanmaku.init.registrate;

import com.tterrag.registrate.util.entry.ItemEntry;
import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.content.item.DanmakuItem;
import dev.xkmc.danmakuapi.content.render.DisplayType;
import dev.xkmc.danmakuapi.content.render.RenderableDanmakuType;
import dev.xkmc.danmakuapi.init.registrate.DanmakuItems;
import net.minecraft.world.item.DyeColor;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.GiantSphereProjectileType;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.GiantYinYangSphereProjectileType;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Stream;

/** GD-owned shapes extend the API rather than changing its built-in enum. */
public final class GDMBullets {

	public enum Shape implements DanmakuBullet {
		MOON, GIANT_YINYANG;

		public int damage() { return this == MOON ? 16 : 14; }
		public boolean bypass() { return true; }
		public String getName() { return name().toLowerCase(Locale.ROOT); }
		public DisplayType display() { return this == MOON ? DisplayType.ADDITIVE : DisplayType.TRANSPARENT; }
		public ItemEntry<DanmakuItem> get(DyeColor color) { return ITEMS[ordinal()][color.ordinal()]; }
	}

	@SuppressWarnings("unchecked")
	private static final ItemEntry<DanmakuItem>[][] ITEMS = new ItemEntry[Shape.values().length][DyeColor.values().length];

	static {
		for (Shape shape : Shape.values()) {
			for (DyeColor color : DyeColor.values()) {
				ITEMS[shape.ordinal()][color.ordinal()] = GensokyoDanmaku.REGISTRATE
						.<DanmakuItem>item(shape.getName() + "_" + color.getName(), p -> new GiantItem(p, shape, color))
						.register();
			}
		}
	}

	public static void register() {}

	public static DanmakuBullet[] values() {
		return Stream.concat(Arrays.stream(DanmakuItems.Bullet.values()), Arrays.stream(Shape.values()))
				.toArray(DanmakuBullet[]::new);
	}

	public static DanmakuBullet byName(String name) {
		String normalized = name.toLowerCase(Locale.ROOT).replace('-', '_');
		return Arrays.stream(values()).filter(type -> type.getName().equals(normalized)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unknown danmaku bullet: " + name));
	}

	private static final class GiantItem extends DanmakuItem {
		private final Shape shape;
		private GiantItem(Properties properties, Shape shape, DyeColor color) {
			super(properties, shape, color, 8);
			this.shape = shape;
		}

		@Override
		protected RenderableDanmakuType<?, ?> buildRenderer() {
			var moon = GensokyoDanmaku.loc("textures/entities/bullet/moon/moon.png");
			return shape == Shape.MOON
					? new GiantSphereProjectileType(moon, shape.display(), 160)
					: new GiantYinYangSphereProjectileType(shape.display(), 160);
		}

		@Override public double modifyFading(double fading) { return 1; }
	}
}
