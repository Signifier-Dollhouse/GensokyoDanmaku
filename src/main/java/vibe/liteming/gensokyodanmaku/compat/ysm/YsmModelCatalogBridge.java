package vibe.liteming.gensokyodanmaku.compat.ysm;

import java.util.Collections;
import java.util.List;

public final class YsmModelCatalogBridge {
	private YsmModelCatalogBridge() {}
	public static List<String> modelIds() { return getAvailableModels(); }
	public static String modelReference(String model) { return model == null ? "" : model; }
	public static String parent(String s) { return ""; }
	public static String animationGroup(String s) { return ""; }
	public static List<String> getAvailableModels() { return Collections.emptyList(); }
	public static List<String> getAvailableTextures(String modelId) { return Collections.emptyList(); }
	public static List<String> getAvailableAnimations(String modelId) { return Collections.emptyList(); }
}
