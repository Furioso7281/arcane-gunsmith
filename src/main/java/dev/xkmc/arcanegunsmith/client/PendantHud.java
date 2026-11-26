package dev.xkmc.arcanegunsmith.client;

import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import dev.xkmc.arcanegunsmith.content.TieredPendantItem;
import net.minecraft.world.item.ItemStack;

/**
 * HUD-side vis capacity for the tiered pendant: Thaumaturge's renderer asks
 * {@code WandVisHelper.getMaxVis}, which would answer with the fallback starter wand parts.
 */
public final class PendantHud {
    private PendantHud() {
    }

    public static int maxVis(ItemStack stack) {
        if (stack.getItem() instanceof TieredPendantItem pendant) {
            return pendant.tier().maxCentivis();
        }
        return WandVisHelper.getMaxVis(stack);
    }
}
