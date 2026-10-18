package vibe.liteming.gensokyodanmaku.content.spell.action;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum HitBehavior implements StringRepresentable {
	DISCARD("discard"),
	EXPIRE("expire"),
	CONTINUE("continue");

	public static final Codec<HitBehavior> CODEC = StringRepresentable.fromEnum(HitBehavior::values);

	private final String name;

	HitBehavior(String name) {
		this.name = name;
	}

	@Override
	@NotNull
	public String getSerializedName() {
		return name;
	}
}
