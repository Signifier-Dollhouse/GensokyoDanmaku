package vibe.liteming.gensokyodanmaku.compat.ysm;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;
import java.util.TreeSet;

/** Narrow YH view of OYSM's loaded model-entry catalog. */
@OnlyIn(Dist.CLIENT)
public final class YsmModelCatalogBridge {
	private YsmModelCatalogBridge() { }

	public static List<String> modelIds() {
		TreeSet<String> ids = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		ids.addAll(YSMClientCompat.loadedModelIds());
		return List.copyOf(ids);
	}

	public static String modelReference(String model) {
		if (model == null || model.isBlank()) return "";
		return YSMClientCompat.modelReference(model);
	}

	public static String parent(String path) {
		if (path == null || path.isEmpty()) return "";
		int slash = path.lastIndexOf('/');
		return slash < 0 ? "" : path.substring(0, slash);
	}

	public static String leaf(String path) {
		if (path == null || path.isEmpty()) return "";
		return path.substring(path.lastIndexOf('/') + 1);
	}

	public static boolean inside(String path, String folder) {
		return folder == null || folder.isEmpty() || path != null && path.startsWith(folder + "/");
	}

	public static String animationGroup(String clip) {
		if (clip == null || clip.isEmpty()) return "";
		String path = clip.replace('.', '/').replace('_', '/');
		if (path.contains("/")) return parent(path);
		String numberedFamily = clip.replaceFirst("[0-9]+$", "");
		return numberedFamily.equals(clip) ? "" : numberedFamily;
	}
	public static List<String> getAvailableModels() { return modelIds(); }
	public static List<String> getAvailableTextures(String model) { return YSMClientCompat.loadedTextureNames(model); }
	public static List<String> getAvailableAnimations(String model) { return YSMClientCompat.loadedAnimationNames(model); }
}
