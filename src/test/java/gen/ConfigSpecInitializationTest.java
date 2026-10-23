package gen;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;

import java.util.Objects;

/** Builds the real config specs and reads every default without starting Minecraft. */
public final class ConfigSpecInitializationTest {

    public static void main(String[] args) throws ReflectiveOperationException {
        verify("client", YHModConfig.CLIENT_SPEC, YHModConfig.CLIENT);
        verify("common", YHModConfig.COMMON_SPEC, YHModConfig.COMMON);
    }

    private static void verify(String name, ModConfigSpec spec, Object holder)
            throws ReflectiveOperationException {
        var config = CommentedConfig.inMemory();
        spec.correct(config);
        if (!spec.isCorrect(config)) throw new AssertionError("Invalid defaults: " + name);
        int checked = 0;
        for (var field : holder.getClass().getFields()) {
            if (field.get(holder) instanceof ModConfigSpec.ConfigValue<?> value) {
                Objects.requireNonNull(value.getDefault(), name + "." + field.getName());
                Objects.requireNonNull(config.get(value.getPath()), "Missing default: " + value.getPath());
                checked++;
            }
        }
        if (checked == 0) throw new AssertionError("No config values checked: " + name);
        System.out.println("Config initialization OK: " + name + " (" + checked + " values)");
    }
}
