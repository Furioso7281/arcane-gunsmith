package dev.xkmc.arcanegunsmith.content;

import dev.xkmc.arcanegunsmith.ArcaneGunsmith;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AGRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ArcaneGunsmith.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<PendantAssemblyRecipe>> PENDANT_ASSEMBLY =
            SERIALIZERS.register("pendant_assembly",
                    () -> new SimpleCraftingRecipeSerializer<>(PendantAssemblyRecipe::new));

    private AGRecipes() {
    }

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }
}
