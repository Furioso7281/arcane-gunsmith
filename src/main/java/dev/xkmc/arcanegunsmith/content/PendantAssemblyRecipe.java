package dev.xkmc.arcanegunsmith.content;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandCap;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * 枪匠吊坠重铸：工作台里放 1 个枪匠吊坠 + 任意 1 个杖端 + 任意 1 个杖柄，重铸成使用该组合的吊坠。
 *
 * <p>Vanilla recipes cannot derive result components from the ingredients, so this is a special
 * crafting recipe. The already socketed focus and the stored vis are preserved; vis is clamped to the
 * new rod's capacity.
 */
public class PendantAssemblyRecipe extends CustomRecipe {
    public PendantAssemblyRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int count = 0;
        boolean pendant = false;
        ItemWandCap cap = null;
        ItemWandRod rod = null;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) {
                continue;
            }
            count++;
            if (stack.getItem() instanceof ItemWandCap foundCap) {
                if (cap != null) {
                    return false;
                }
                cap = foundCap;
            } else if (stack.getItem() instanceof ItemWandRod foundRod) {
                if (rod != null) {
                    return false;
                }
                rod = foundRod;
            } else if (stack.getItem() == AGItems.GUNSMITH_PENDANT.get()) {
                if (pendant) {
                    return false;
                }
                pendant = true;
            } else {
                return false;
            }
        }
        return count == 3 && pendant && cap != null && rod != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack pendant = ItemStack.EMPTY;
        WandCap cap = null;
        WandRod rod = null;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof ItemWandCap foundCap) {
                cap = foundCap.cap();
            } else if (stack.getItem() instanceof ItemWandRod foundRod) {
                rod = foundRod.rod();
            } else if (stack.getItem() == AGItems.GUNSMITH_PENDANT.get()) {
                pendant = stack;
            }
        }
        if (pendant.isEmpty() || cap == null || rod == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = pendant.copy();
        result.set(TTDataComponents.WAND_PARTS.get(), new WandParts(cap, rod, rod.staff()));
        int max = WandVisHelper.getMaxVis(result);
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            if (WandVisHelper.getVis(result, aspect) > max) {
                WandVisHelper.storeVis(result, aspect, max);
            }
        }
        return result;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return new ItemStack(AGItems.GUNSMITH_PENDANT.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return AGRecipes.PENDANT_ASSEMBLY.get();
    }
}
