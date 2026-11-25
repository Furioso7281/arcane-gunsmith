package dev.xkmc.arcanegunsmith.client;

import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import dev.xkmc.arcanegunsmith.content.AGItems;
import dev.xkmc.arcanegunsmith.content.GunsmithPendantItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Client-only tint: the pendant texture is a white slime ball, tinted by the socketed focus's spell
 * color. Falls back to plain white when there is no focus or no client level yet.
 *
 * <p>Item colors are ARGB and the alpha channel must be opaque, otherwise the whole item renders
 * invisible. Spells.color returns an RGB value (no usable alpha), so the alpha is forced to 0xFF.
 */
public final class PendantColors {
    public static final int WHITE = 0xFFFFFFFF;

    private PendantColors() {
    }

    public static void register(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> tintIndex == 0 ? colorOf(stack) : -1, AGItems.GUNSMITH_PENDANT.get());
    }

    public static int colorOf(ItemStack stack) {
        Spell spell = GunsmithPendantItem.spellOf(stack);
        if (spell == null || spell.isEmpty()) {
            return WHITE;
        }
        if (Minecraft.getInstance().level == null) {
            return WHITE;
        }
        return (Spells.color(Minecraft.getInstance().level.registryAccess(), spell) & 0xFFFFFF) | 0xFF000000;
    }
}
