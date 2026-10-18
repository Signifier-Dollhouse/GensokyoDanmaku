package vibe.liteming.gensokyodanmaku.content.spell.definition;
import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.api.DanmakuLaser;
import dev.xkmc.danmakuapi.init.registrate.DanmakuItems;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

/**
 * Shared Codec definitions used across spell action/config classes.
 */
public class SpellCodecs {

	public static final Codec<Vec3> VEC3_CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.DOUBLE.fieldOf("x").forGetter(Vec3::x),
			Codec.DOUBLE.fieldOf("y").forGetter(Vec3::y),
			Codec.DOUBLE.fieldOf("z").forGetter(Vec3::z)
	).apply(i, Vec3::new));

	public static final Codec<DyeColor> DYE_COLOR_CODEC = Codec.STRING.xmap(
			s -> DyeColor.valueOf(s.toUpperCase()),
			c -> c.name().toLowerCase()
	);

	public static final Codec<DanmakuBullet> BULLET_CODEC = Codec.STRING.comapFlatMap(
			s -> {
				try { return com.mojang.serialization.DataResult.success(vibe.liteming.gensokyodanmaku.init.registrate.GDMBullets.byName(s)); }
				catch (IllegalArgumentException exception) { return com.mojang.serialization.DataResult.error(exception::getMessage); }
			},
			DanmakuBullet::getName
	);

	public static final Codec<DanmakuLaser> LASER_CODEC = Codec.STRING.xmap(
			s -> DanmakuItems.Laser.valueOf(s.toUpperCase()),
			l -> l instanceof DanmakuItems.Laser dl ? dl.name : l.toString()
	);

}
