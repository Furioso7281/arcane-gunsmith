package dev.xkmc.arcanegunsmith.content;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import net.minecraft.resources.ResourceKey;



/**
 * Fixed pendant tiers. The old wand cap/rod assembly was removed because it was far too strong;
 * every tier now has explicit vis capacity, cost factors and regeneration.
 *
 * <p>Cost model: the base cost of every aspect is multiplied by {@link #costFactor()}, except the
 * tier's special aspect which is multiplied by {@link #specialCostFactor()} instead (override, not
 * a second multiplication). Regeneration is {@code configuredRate * regenFactor}.
 */
public enum PendantTier {
    CRUDE("crude_pendant", 0xC1693A, 5, 1.25F, 0.50F, null, 1.0F),
    COMMON("common_pendant", 0xC9C9D6, 10, 1.10F, 0.75F, null, 1.0F),
    FLAME("flame_pendant", 0xFF5A01, 10, 1.25F, 0.75F, TTAspects.IGNIS, 0.50F),
    EARTH("earth_pendant", 0x56C000, 10, 1.25F, 0.75F, TTAspects.TERRA, 0.50F),
    GALE("gale_pendant", 0xFFFF7E, 10, 1.25F, 0.75F, TTAspects.AER, 0.50F),
    TIDE("tide_pendant", 0x3CD1BC, 10, 1.25F, 0.75F, TTAspects.AQUA, 0.50F),
    ORDER("order_pendant", 0xD5E0EC, 10, 1.25F, 0.80F, TTAspects.ORDO, 0.60F),
    CHAOS("chaos_pendant", 0x404040, 10, 1.25F, 0.80F, TTAspects.PERDITIO, 0.60F),
    ARCANE("arcane_pendant", 0x6E4A9E, 20, 0.90F, 1.00F, null, 1.0F),
    VOID("void_pendant", 0x1D6E6E, 40, 0.80F, 1.25F, null, 1.0F),
    ORIGIN("origin_pendant", 0x4B3568, 50, 0.60F, 1.50F, null, 1.0F),
    SUPREME("supreme_pendant", 0x4A3B3A, 40, 0.60F, 2.00F, null, 1.0F);

    private final String id;
    private final int ringColor;
    private final int maxVis;
    private final float costFactor;
    private final float regenFactor;
    private final ResourceKey<IAspect> specialAspect;
    private final float specialCostFactor;

    PendantTier(String id, int ringColor, int maxVis, float costFactor, float regenFactor,
                ResourceKey<IAspect> specialAspect, float specialCostFactor) {
        this.id = id;
        this.ringColor = ringColor;
        this.maxVis = maxVis;
        this.costFactor = costFactor;
        this.regenFactor = regenFactor;
        this.specialAspect = specialAspect;
        this.specialCostFactor = specialCostFactor;
    }

    public String id() {
        return id;
    }

    /** Opaque ARGB for the outer ring. */
    public int ringColor() {
        return ringColor | 0xFF000000;
    }

    /** Max vis per primal aspect. */
    public int maxVis() {
        return maxVis;
    }

    public int maxCentivis() {
        return maxVis * 100;
    }

    public float costFactor() {
        return costFactor;
    }

    public float regenFactor() {
        return regenFactor;
    }

    public ResourceKey<IAspect> specialAspect() {
        return specialAspect;
    }

    public float specialCostFactor() {
        return specialCostFactor;
    }

    /** Cost multiplier for one aspect: special aspect overrides the general factor. */
    public float factorFor(ResourceKey<IAspect> aspect) {
        return specialAspect != null && specialAspect.equals(aspect) ? specialCostFactor : costFactor;
    }

    public int regenCentivisPerSecond(int configuredVisPerSecond) {
        return Math.round(configuredVisPerSecond * 100.0F * regenFactor);
    }

    public static PendantTier byId(String id) {
        for (PendantTier tier : values()) {
            if (tier.id.equals(id)) {
                return tier;
            }
        }
        return null;
    }
}
