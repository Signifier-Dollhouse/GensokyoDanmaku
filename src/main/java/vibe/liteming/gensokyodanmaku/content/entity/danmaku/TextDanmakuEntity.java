package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import dev.xkmc.danmakuapi.content.particle.DanmakuParticleHelper;
import vibe.liteming.gensokyodanmaku.util.GlyphRuns;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

@SerialClass
public class TextDanmakuEntity extends RuntimeDanmakuLaserEntity {

	public static final float DEFAULT_SIZE = 0.4f;
	private static final float MIN_SIZE = 0.05f;

	@SerialField
	public String text = "";
	@SerialField
	public String backText = "";
	@SerialField
	public int textColor = 0xFFFFFFFF;
	@SerialField
	public boolean perChar = false;
	@SerialField
	public float roll = 0;
	@SerialField
	public float size = DEFAULT_SIZE;

	public TextDanmakuEntity(EntityType<? extends TextDanmakuEntity> pEntityType, Level pLevel) {
		super(pEntityType, pLevel);
	}

	public TextDanmakuEntity(EntityType<? extends TextDanmakuEntity> pEntityType, LivingEntity pShooter, Level pLevel) {
		super(pEntityType, pShooter, pLevel);
	}

	public void configureText(String text, float size, int textColor) {
		this.text = text == null ? "" : text;
		this.textColor = textColor;
		this.size = clampSize(size);
		this.length = computeAutoLength(this.text, this.size);
		refreshDimensions();
	}

	public static float computeAutoLength(String text, float size) {
		// Count decoded code points: "\\uE001" is one glyph slot, not six.
		int count = GlyphRuns.count(text);
		if (count <= 0) {
			return clampSize(size);
		}
		return count * clampSize(size);
	}

	private static float clampSize(float size) {
		return Math.max(MIN_SIZE, size);
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return super.getDimensions(pose).scale(size / DEFAULT_SIZE);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag nbt) {
		super.readAdditionalSaveData(nbt);
		size = clampSize(size);
		length = computeAutoLength(text, size);
		refreshDimensions();
	}

	@Override
	public void readSpawnData(RegistryFriendlyByteBuf data) {
		super.readSpawnData(data);
		size = clampSize(size);
		length = computeAutoLength(text, size);
		refreshDimensions();
	}

	@Override
	public TraceableEntity asTraceable() {
		return this;
	}

	public boolean fullBright() {
		return true;
	}

	@Override
	public void poof() {
		if (!level().isClientSide()) return;
		int col = textColor & 0x00FFFFFF;
		var pos = position().add(0, getBbHeight() / 2, 0);
		DanmakuParticleHelper.line(level(), pos, getForward(), col, length, getBbWidth() / 2, random);
	}

}
