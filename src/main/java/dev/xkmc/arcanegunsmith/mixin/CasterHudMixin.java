package dev.xkmc.arcanegunsmith.mixin;

import dev.xkmc.arcanegunsmith.client.CasterHudPick;
import dev.xkmc.arcanegunsmith.client.PendantHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reuses Thaumaturge's caster HUD for the worn pendant.
 *
 * <p>Targets are mod classes, so no remapping is needed; MC members inside the redirect are official
 * names (NeoForge keeps Mojang names at runtime). {@code require = 0} keeps the game bootable if a
 * future Thaumaturge changes these private members - only the HUD addition is lost then.
 */
@Mixin(targets = "com.leclowndu93150.thaumaturge.client.hud.CasterHudOverlay", remap = false)
public abstract class CasterHudMixin {
    @Inject(method = "isVisible", at = @At("RETURN"), cancellable = true, require = 0)
    private static void arcane_gunsmith$showForWornPendant(Minecraft minecraft, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && CasterHudPick.shouldShow(minecraft)) {
            cir.setReturnValue(true);
        }
    }

    @Redirect(
            method = "renderDial",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"),
            require = 0
    )
    private static ItemStack arcane_gunsmith$mainHandOrPendant(LocalPlayer player) {
        return CasterHudPick.pickHeldOrCurio(player);
    }

    @Redirect(
            method = "renderDial",
            at = @At(value = "INVOKE",
                    target = "Lcom/leclowndu93150/thaumaturge/content/wands/WandVisHelper;getMaxVis(Lnet/minecraft/world/item/ItemStack;)I"),
            require = 0
    )
    private static int arcane_gunsmith$maxVis(ItemStack stack) {
        return PendantHud.maxVis(stack);
    }
}
