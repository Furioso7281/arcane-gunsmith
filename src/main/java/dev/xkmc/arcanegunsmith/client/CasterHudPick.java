package dev.xkmc.arcanegunsmith.client;

import com.leclowndu93150.thaumaturge.api.casters.FocusCaster;
import dev.xkmc.arcanegunsmith.content.AGItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.Optional;

/**
 * Client-side helper for Thaumaturge's caster HUD.
 *
 * <p>Thaumaturge decides whether to draw the vis HUD by checking if the main or off hand holds a
 * {@link FocusCaster}; the pendant is a FocusCaster but lives in a Curios slot. These helpers let the
 * HUD pick the worn pendant when neither hand holds a caster, so the same vanila wand HUD logic
 * (dial / left HUD gauge, aspect bars, focus cost marks) is reused unchanged.
 */
public final class CasterHudPick {
    private CasterHudPick() {
    }

    private static Optional<ItemStack> wornPendant(LocalPlayer player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(handler -> handler.findFirstCurio(stack -> stack.getItem() == AGItems.GUNSMITH_PENDANT.get()))
                .map(result -> result.stack());
    }

    /** True when the pendant should make the caster HUD visible (no caster in either hand). */
    public static boolean shouldShow(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || !minecraft.mouseHandler.isMouseGrabbed()) {
            return false;
        }
        if (player.getMainHandItem().getItem() instanceof FocusCaster
                || player.getOffhandItem().getItem() instanceof FocusCaster) {
            return true;
        }
        return wornPendant(player).isPresent();
    }

    /**
     * Replacement for the main-hand lookup inside Thaumaturge's dial renderer: prefer a caster in
     * either hand, otherwise fall back to the worn pendant, otherwise the real main hand.
     */
    public static ItemStack pickHeldOrCurio(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof FocusCaster) {
            return main;
        }
        ItemStack offhand = player.getOffhandItem();
        if (offhand.getItem() instanceof FocusCaster) {
            return offhand;
        }
        return wornPendant(player).orElse(main);
    }
}
