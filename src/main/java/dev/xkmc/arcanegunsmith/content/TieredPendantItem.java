package dev.xkmc.arcanegunsmith.content;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.casters.FocusCaster;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.content.casters.SocketedFocus;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.List;
import java.util.Locale;

/**
 * 分级枪匠吊坠.
 *
 * <p>All tiers share the socketed-focus / Curios behaviour; the tier only changes vis capacity, cost
 * factors and the self-charging rate. Vis is still the Thaumaturge {@code thaumaturge:wand_vis}
 * component (read/written through {@link WandVisHelper}), so the recycled caster HUD keeps working.
 */
public class TieredPendantItem extends Item implements FocusCaster, ICurioItem {
    public static final String SOCKET_ID = "gunsmith_pendant";

    private final PendantTier tier;

    public TieredPendantItem(Properties properties, PendantTier tier) {
        super(properties);
        this.tier = tier;
    }

    public PendantTier tier() {
        return tier;
    }

    public static PendantTier tierOf(ItemStack stack) {
        return stack.getItem() instanceof TieredPendantItem pendant ? pendant.tier : null;
    }

    private static DataComponentType<SocketedFocus> focusComponent() {
        return TTDataComponents.SOCKETED_FOCUS.get();
    }

    public static boolean hasFocus(ItemStack stack) {
        return !socketed(stack).isEmpty();
    }

    public static ItemStack socketed(ItemStack stack) {
        SocketedFocus focus = stack.get(focusComponent());
        return focus == null ? ItemStack.EMPTY : focus.focus();
    }

    public static Spell spellOf(ItemStack pendant) {
        ItemStack focus = socketed(pendant);
        return focus.isEmpty() ? null : Spells.spellOf(focus);
    }

    // ------------------------------------------------------------------------------------------
    // Vis
    // ------------------------------------------------------------------------------------------

    public static int maxCentivis(ItemStack stack) {
        PendantTier tier = tierOf(stack);
        return tier == null ? 0 : tier.maxCentivis();
    }

    public static int vis(ItemStack stack, ResourceKey<IAspect> aspect) {
        return WandVisHelper.getVis(stack, aspect);
    }

    public static void storeVis(ItemStack stack, ResourceKey<IAspect> aspect, int centivis) {
        WandVisHelper.storeVis(stack, aspect, centivis);
    }

    public static void fillVis(ItemStack stack) {
        int max = maxCentivis(stack);
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            storeVis(stack, aspect, max);
        }
    }

    public static void clearVis(ItemStack stack) {
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            storeVis(stack, aspect, 0);
        }
    }

    /** Adds {@code centivis} to every primal aspect, clamped to the tier capacity. */
    public void regenerate(ItemStack stack, int centivis) {
        if (centivis <= 0) {
            return;
        }
        int max = tier.maxCentivis();
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            int current = vis(stack, aspect);
            if (current >= max) {
                continue;
            }
            storeVis(stack, aspect, Math.min(max, current + centivis));
        }
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        if (!(slotContext.entity().level() instanceof ServerLevel level)) {
            return;
        }
        if (level.getGameTime() % 20L != 0L) {
            return;
        }
        regenerate(stack, tier.regenCentivisPerSecond(AGConfig.regenPerSecond()));
    }

    // ------------------------------------------------------------------------------------------
    // FocusCaster
    // ------------------------------------------------------------------------------------------

    @Override
    public ItemStack socketedFocus(ItemStack stack) {
        return socketed(stack).copy();
    }

    @Override
    public void socketFocus(ItemStack stack, ItemStack focus) {
        if (focus == null || focus.isEmpty()) {
            stack.remove(focusComponent());
        } else {
            stack.set(focusComponent(), new SocketedFocus(focus.copy()));
        }
    }

    @Override
    public float visCostFactor(ItemStack stack, Player player, boolean simulate) {
        return 1.0F;
    }

    @Override
    public boolean drawVis(ItemStack stack, Player player, float amount, boolean simulate, boolean notify) {
        return true;
    }

    @Override
    public BlockState rememberedBlock(ItemStack stack) {
        return Blocks.AIR.defaultBlockState();
    }

    // ------------------------------------------------------------------------------------------
    // Presentation
    // ------------------------------------------------------------------------------------------

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.arcane_gunsmith." + tier.id());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return hasFocus(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ItemStack focus = socketed(stack);
        if (focus.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.empty").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.hint").withStyle(ChatFormatting.DARK_PURPLE));
        } else {
            tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.focus", focus.getHoverName()).withStyle(ChatFormatting.AQUA));
            Spell spell = Spells.spellOf(focus);
            if (spell != null && !spell.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.spell").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.capacity", tier.maxVis())
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(visLine(stack).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.cost", percent(tier.costFactor()))
                .withStyle(ChatFormatting.BLUE));
        if (tier.specialAspect() != null) {
            tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.cost.special",
                    Component.translatable("aspect.thaumaturge." + tier.specialAspect().location().getPath()),
                    percent(tier.specialCostFactor())).withStyle(ChatFormatting.BLUE));
        }
        float perSecond = AGConfig.regenPerSecond() * tier.regenFactor();
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.regen", format(perSecond))
                .withStyle(ChatFormatting.DARK_GREEN));
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.slot",
                Component.translatable("curios.identifier.gunsmith_pendant")).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.cast").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String percent(float factor) {
        return format(factor * 100.0F) + "%";
    }

    private static String format(float value) {
        if (Math.abs(value - Math.round(value)) < 0.001F) {
            return String.valueOf(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private net.minecraft.network.chat.MutableComponent visLine(ItemStack stack) {
        var line = Component.empty();
        boolean first = true;
        int max = tier.maxCentivis();
        for (ResourceKey<IAspect> key : TTAspects.PRIMALS) {
            if (!first) {
                line.append(Component.literal(" · "));
            }
            first = false;
            line.append(Component.translatable("aspect.thaumaturge." + key.location().getPath()))
                    .append(Component.literal(" " + (vis(stack, key) / 100) + "/" + (max / 100)));
        }
        return line;
    }

    @Override
    public boolean canEquip(SlotContext slotContext, ItemStack stack) {
        return SOCKET_ID.equals(slotContext.identifier());
    }
}
