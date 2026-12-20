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
import vibe.liteming.gensokyodanmaku.client.render.danmaku.CrossProjectileType;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.LayeredRotatingProjectileType;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Stream;

/** GD-owned shapes extend the API rather than changing its built-in enum. */
public final class GDMBullets {

	public enum Shape implements DanmakuBullet {
		MOON, GIANT_YINYANG, CUSTOM, YINYANG_2D;

		public int damage() { return switch (this) { case MOON -> 16; case GIANT_YINYANG -> 14; case CUSTOM -> 4; case YINYANG_2D -> 6; }; }
		public boolean bypass() { return this != CUSTOM; }
		public String getName() { return this == YINYANG_2D ? "yinyang-2d" : name().toLowerCase(Locale.ROOT); }
		public float size() { return switch (this) { case CUSTOM -> 1; case YINYANG_2D -> 2; default -> 8; }; }
		public boolean isGiant() { return this == MOON || this == GIANT_YINYANG; }
		public DisplayType display() { return this == MOON ? DisplayType.ADDITIVE : this == CUSTOM ? DisplayType.SOLID : DisplayType.TRANSPARENT; }
		public ItemEntry<DanmakuItem> get(DyeColor color) { return ITEMS[ordinal()][color.ordinal()]; }
	}

	@SuppressWarnings("unchecked")
	private static final ItemEntry<DanmakuItem>[][] ITEMS = new ItemEntry[Shape.values().length][DyeColor.values().length];

	// Spell codecs can resolve bullet names before the item registry is available.
	public static void register() {
		for (Shape shape : Shape.values()) {
			for (DyeColor color : DyeColor.values()) {
				ITEMS[shape.ordinal()][color.ordinal()] = GensokyoDanmaku.REGISTRATE
						.<DanmakuItem>item(shape.getName() + "_" + color.getName(), p -> new ShapeItem(p, shape, color))
						.register();
			}
		}
	}

	public static DanmakuBullet[] values() {
		return Stream.concat(Arrays.stream(DanmakuItems.Bullet.values()), Arrays.stream(Shape.values()))
				.toArray(DanmakuBullet[]::new);
	}

	public static DanmakuBullet byName(String name) {
		String normalized = name.toLowerCase(Locale.ROOT).replace('-', '_');
		return Arrays.stream(values()).filter(type -> type.getName().replace('-', '_').equals(normalized)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unknown danmaku bullet: " + name));
	}

	private static final class ShapeItem extends DanmakuItem {
		private final Shape shape;
		private ShapeItem(Properties properties, Shape shape, DyeColor color) {
			super(properties, shape, color, shape.size());
			this.shape = shape;
		}

		@Override
		protected RenderableDanmakuType<?, ?> buildRenderer() {
			var moon = GensokyoDanmaku.loc("textures/entities/bullet/moon/moon.png");
			return switch (shape) {
				case MOON -> new GiantSphereProjectileType(moon, shape.display(), 120);
				case GIANT_YINYANG -> new GiantYinYangSphereProjectileType(shape.display(), 80);
				case CUSTOM -> new CrossProjectileType(dev.xkmc.danmakuapi.init.DanmakuAPI.loc("textures/entity/bullet/circle/white.png"), shape.display());
				case YINYANG_2D -> new LayeredRotatingProjectileType(
						GensokyoDanmaku.loc("textures/entities/bullet/giant_yinyang/tint.png"),
						GensokyoDanmaku.loc("textures/entities/bullet/giant_yinyang/white_overlay.png"), shape.display(), 80);
			};
		}

		@Override public double modifyFading(double fading) { return shape.isGiant() ? 1 : fading; }
	}
}
