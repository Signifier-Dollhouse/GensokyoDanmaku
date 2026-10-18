package vibe.liteming.gensokyodanmaku.content.spell.preview;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.joml.Quaternionf;

import java.lang.reflect.Field;

public class CameraOrientationHelper {

	private static Field CAMERA_ORIENTATION_FIELD = null;
	private static boolean LOOKUP_ATTEMPTED = false;

	public static Quaternionf get(EntityRenderDispatcher dispatcher) {
		try {
			ensureField(dispatcher);
			if (CAMERA_ORIENTATION_FIELD != null) {
				return (Quaternionf) CAMERA_ORIENTATION_FIELD.get(dispatcher);
			}
		} catch (Throwable ignored) {
		}
		return dispatcher.cameraOrientation();
	}

	public static void set(EntityRenderDispatcher dispatcher, Quaternionf orientation) {
		try {
			ensureField(dispatcher);
			if (CAMERA_ORIENTATION_FIELD != null) {
				CAMERA_ORIENTATION_FIELD.set(dispatcher, orientation);
			}
		} catch (Throwable ignored) {
		}
	}

	private static void ensureField(EntityRenderDispatcher dispatcher) {
		if (CAMERA_ORIENTATION_FIELD != null || LOOKUP_ATTEMPTED) return;
		LOOKUP_ATTEMPTED = true;
		try {
			Quaternionf current = dispatcher.cameraOrientation();
			for (Field f : EntityRenderDispatcher.class.getDeclaredFields()) {
				if (f.getType() == Quaternionf.class) {
					f.setAccessible(true);
					try {
						if (current == null || f.get(dispatcher) == current) {
							CAMERA_ORIENTATION_FIELD = f;
							return;
						}
					} catch (Throwable ignored) {
					}
				}
			}
			// Fallback: first Quaternionf field found
			for (Field f : EntityRenderDispatcher.class.getDeclaredFields()) {
				if (f.getType() == Quaternionf.class) {
					f.setAccessible(true);
					CAMERA_ORIENTATION_FIELD = f;
					return;
				}
			}
		} catch (Throwable ignored) {
		}
	}
}
