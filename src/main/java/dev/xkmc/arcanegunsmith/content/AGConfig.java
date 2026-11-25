package dev.xkmc.arcanegunsmith.content;

import dev.xkmc.arcanegunsmith.ArcaneGunsmith;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common config. Currently only the pendant's self-charging rate; it can also be changed in game via
 * {@code /arcane_gunsmith config regen <n>}, which writes the value back to disk.
 */
public final class AGConfig {
    public static final int DEFAULT_REGEN_PER_SECOND = 1;
    public static final int MIN_REGEN_PER_SECOND = 0;
    public static final int MAX_REGEN_PER_SECOND = 1000;

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue REGEN_PER_SECOND;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        REGEN_PER_SECOND = builder
                .comment("Vis points regenerated per primal aspect per second while the pendant is worn.",
                        "0 disables self-charging. Default: 1")
                .defineInRange("visRegenPerSecond", DEFAULT_REGEN_PER_SECOND, MIN_REGEN_PER_SECOND, MAX_REGEN_PER_SECOND);
        SPEC = builder.build();
    }

    private AGConfig() {
    }

    public static void init(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
    }

    public static int regenPerSecond() {
        try {
            return clamp(REGEN_PER_SECOND.get());
        } catch (IllegalStateException e) {
            // config not loaded yet (very early tooltip / dedicated server startup)
            return DEFAULT_REGEN_PER_SECOND;
        }
    }

    public static int setRegenPerSecond(int value) {
        int clamped = clamp(value);
        REGEN_PER_SECOND.set(clamped);
        save();
        return clamped;
    }

    public static void reset() {
        REGEN_PER_SECOND.set(DEFAULT_REGEN_PER_SECOND);
        save();
    }

    private static void save() {
        try {
            SPEC.save();
        } catch (Exception e) {
            ArcaneGunsmith.LOG.warn("[arcane_gunsmith] could not save the config file; the change only applies to this session", e);
        }
    }

    public static int clamp(int value) {
        return Math.max(MIN_REGEN_PER_SECOND, Math.min(MAX_REGEN_PER_SECOND, value));
    }
}
