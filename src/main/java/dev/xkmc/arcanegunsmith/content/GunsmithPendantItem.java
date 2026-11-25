package dev.xkmc.arcanegunsmith.content;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.casters.FocusCaster;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.casters.SocketedFocus;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandCap;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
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

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 枪匠吊坠框架 / 枪匠吊坠.
 *
 * <p>Implements {@link FocusCaster} so Thaumaturge's own "change focus" key handler and
 * {@code CasterManager#changeFocus} treat it exactly like {@code thaumaturge:wand}.
 *
 * <p>Vis is stored in Thaumaturge's own {@code thaumaturge:wand_vis} component through
 * {@link WandVisHelper}, with the capacity and cost modifiers coming from the assembled
 * {@code thaumaturge:wand_parts} (a wand cap + wand rod pair). The pendant self-charges through
 * {@link #curioTick}: every second each primal aspect gains the configured number of vis points.
 */
public class GunsmithPendantItem extends Item implements FocusCaster, ICurioItem {
    public static final String SOCKET_ID = "gunsmith_pendant";

    private static Map<WandCap, Item> capItems;
    private static Map<WandRod, Item> rodItems;

    public GunsmithPendantItem(Properties properties) {
        super(properties);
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
    // Vis / wand parts helpers
    // ------------------------------------------------------------------------------------------

    public static WandParts parts(ItemStack stack) {
        return WandVisHelper.getParts(stack);
    }

    /** Capacity in centivis, the same value for every primal aspect. */
    public static int maxCentivis(ItemStack stack) {
        return WandVisHelper.getMaxVis(stack);
    }

    public static int vis(ItemStack stack, ResourceKey<IAspect> aspect) {
        return WandVisHelper.getVis(stack, aspect);
    }

    public static void fillVis(ItemStack stack) {
        int max = maxCentivis(stack);
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            WandVisHelper.storeVis(stack, aspect, max);
        }
    }

    public static void clearVis(ItemStack stack) {
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            WandVisHelper.storeVis(stack, aspect, 0);
        }
    }

    public static void addVis(ItemStack stack, int visPerPrimal) {
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            WandVisHelper.addVis(stack, aspect, visPerPrimal, true);
        }
    }

    private static void ensurePartCache() {
        if (capItems != null) {
            return;
        }
        Map<WandCap, Item> caps = new IdentityHashMap<>();
        Map<WandRod, Item> rods = new IdentityHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof ItemWandCap cap) {
                caps.put(cap.cap(), item);
            } else if (item instanceof ItemWandRod rod) {
                rods.put(rod.rod(), item);
            }
        }
        capItems = caps;
        rodItems = rods;
    }

    private static Component partName(boolean cap, Object part) {
        ensurePartCache();
        Item item = (cap ? capItems : rodItems).get(part);
        return item == null ? Component.literal("?") : Component.translatable(item.getDescriptionId());
    }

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
        // Base factor only: the assembled cap's per-aspect modifier is applied by WandVisHelper#payCosts.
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

    /**
     * Self-charging while worn.
     *
     * <p>Every server tick the assembled rod's own {@code onUpdate} is invoked (exactly like a wand in
     * the inventory), which keeps rod-specific behaviour such as primal/elemental rods slowly charging
     * their aspect. Independently, every 20 ticks each primal aspect gains the configured amount.
     */
    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        if (!(slotContext.entity().level() instanceof ServerLevel level)) {
            return;
        }
        WandParts parts = parts(stack);
        if (parts.rod().onUpdate() != null && slotContext.entity() instanceof Player player) {
            parts.rod().onUpdate().onUpdate(stack, player);
        }
        if (level.getGameTime() % 20L != 0L) {
            return;
        }
        int regen = AGConfig.regenPerSecond();
        if (regen <= 0) {
            return;
        }
        addVis(stack, regen);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(hasFocus(stack)
                ? "item.arcane_gunsmith.gunsmith_pendant"
                : "item.arcane_gunsmith.gunsmith_pendant_frame");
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
        WandParts parts = parts(stack);
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.parts",
                partName(true, parts.cap()), partName(false, parts.rod())).withStyle(ChatFormatting.BLUE));
        int max = maxCentivis(stack);
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.capacity", max / 100)
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(visLine(stack, max).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.regen",
                AGConfig.regenPerSecond()).withStyle(ChatFormatting.DARK_GREEN));
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.slot",
                Component.translatable("curios.identifier.gunsmith_pendant")).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.arcane_gunsmith.pendant.cast").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static net.minecraft.network.chat.MutableComponent visLine(ItemStack stack, int maxCentivis) {
        var line = Component.empty();
        boolean first = true;
        for (ResourceKey<IAspect> key : TTAspects.PRIMALS) {
            if (!first) {
                line.append(Component.literal(" · "));
            }
            first = false;
            line.append(Component.translatable("aspect.thaumaturge." + key.location().getPath()))
                    .append(Component.literal(" " + (vis(stack, key) / 100) + "/" + (maxCentivis / 100)));
        }
        return line;
    }
    @Override
    public boolean canEquip(SlotContext slotContext, ItemStack stack) {
        return SOCKET_ID.equals(slotContext.identifier());
    }
}
