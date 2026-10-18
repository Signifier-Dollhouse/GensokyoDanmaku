package vibe.liteming.gensokyodanmaku.compat.ysm;

import com.mojang.serialization.Codec;

public record YsmRenderConfig(boolean enabled, String modelId, String animation) {
    public static final YsmRenderConfig EMPTY = new YsmRenderConfig(false, "", "");
    public static final Codec<YsmRenderConfig> CODEC = Codec.unit(EMPTY);

    public String model() { return modelId; }
    public String texture() { return ""; }
    public String hint() { return ""; }
    public int duration() { return 0; }
    public String clearTarget() { return ""; }
    public YsmRenderConfig withModel(String m) { return new YsmRenderConfig(enabled, m, animation); }
    public YsmRenderConfig withTexture(String t) { return this; }
    public YsmRenderConfig withHint(String h) { return this; }
    public YsmRenderConfig withDuration(int d) { return this; }
    public YsmRenderConfig withClearTarget(String c) { return this; }
}
