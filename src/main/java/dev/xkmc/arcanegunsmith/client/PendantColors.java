package dev.xkmc.arcanegunsmith.client;

import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import dev.xkmc.arcanegunsmith.content.AGItems;
import dev.xkmc.arcanegunsmith.content.TieredPendantItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Two-layer tint for the tiered pendants.
 *
 * <p>tint 0 = outer ring: the tier colour (opaque).<br>
 * tint 1 = centre disc: the socketed focus's spell colour, or fully transparent when no focus is
 * installed (so the centre hole shows through).
 */
public final class PendantColors {
    private PendantColors() {
    }

    public static void register(RegisterColorHandlersEvent.Item event) {
        Item[] items = AGItems.pendantItems().toArray(new Item[0]);
        event.register(PendantColors::color, items);
    }

    private static int color(ItemStack stack, int tintIndex) {
        if (!(stack.getItem() instanceof TieredPendantItem pendant)) {
            return -1;
        }
        if (tintIndex == 0) {
            return pendant.tier().ringColor();
        }
        if (tintIndex != 1) {
            return -1;
        }
        ItemStack focus = pendant.socketedFocus(stack);
        if (focus.isEmpty()) {
            return 0x00000000;
        }
        Spell spell = Spells.spellOf(focus);
        if (spell == null || spell.isEmpty()) {
            return 0x00000000;
        }
        if (Minecraft.getInstance().level == null) {
            return 0xFFFFFFFF;
        }
        return (Spells.color(Minecraft.getInstance().level.registryAccess(), spell) & 0xFFFFFF) | 0xFF000000;
    }
}
