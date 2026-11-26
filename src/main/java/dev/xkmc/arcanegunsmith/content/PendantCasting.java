package dev.xkmc.arcanegunsmith.content;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.spell.FocusTier;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellSummary;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellEngine;
import com.leclowndu93150.thaumaturge.content.spell.item.FocusItems;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import dev.xkmc.arcanegunsmith.ArcaneGunsmith;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.LogicalSide;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vis-gated spell casting on gun shots, driven by the pendant tier.
 *
 * <p>Cost pipeline: {@code SpellEngine.firePre} -> {@code WandVisHelper.primalSplit} -> multiply each
 * primal aspect by the tier's cost factor (special aspect overrides) -> check the pendant's own vis
 * pool -> pay -> {@code SpellEngine.execute}. If anything is unaffordable nothing is consumed and the
 * shot stays a plain gunshot.
 */
public final class PendantCasting {
    private PendantCasting() {
    }

    public static void onGunFirePost(GunFirePostEvent event) {
        if (event.getLogicalSide() != LogicalSide.SERVER) {
            return;
        }
        LivingEntity shooter = event.getShooter();
        if (shooter == null) {
            return;
        }
        ItemStack pendant = equippedPendant(shooter);
        if (pendant.isEmpty()) {
            return;
        }
        cast(shooter, pendant);
    }

    public static ItemStack equippedPendant(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity)
                .flatMap(handler -> handler.findFirstCurio(stack -> stack.getItem() instanceof TieredPendantItem))
                .map(SlotResult::stack)
                .orElse(ItemStack.EMPTY);
    }

    public static boolean cast(LivingEntity caster, ItemStack pendant) {
        if (!(pendant.getItem() instanceof TieredPendantItem pendantItem)) {
            return false;
        }
        ItemStack focus = pendantItem.socketedFocus(pendant);
        if (focus.isEmpty()) {
            return false;
        }
        Spell spell = Spells.spellOf(focus);
        if (spell == null || spell.isEmpty()) {
            return false;
        }
        if (!(caster.level() instanceof ServerLevel level)) {
            return false;
        }
        FocusTier focusTier = Spells.tierOf(focus).orElse(null);
        if (focusTier == null) {
            return false;
        }
        Player player = caster instanceof Player p ? p : null;
        SpellSummary summary = Spells.analyze(spell, focusTier, level.registryAccess(), player);
        if (!summary.valid()) {
            return false;
        }
        SpellCastEvent.Pre pre = SpellEngine.firePre(caster, pendant, spell, 1.0F, summary.vis());
        if (pre.isCanceled()) {
            return false;
        }
        Map<ResourceKey<IAspect>, Integer> costs = costs(pendantItem.tier(), pre.visCost(), summary, level.registryAccess());
        int total = total(costs);
        boolean creative = player != null && player.getAbilities().instabuild;
        if (total > 0 && !creative) {
            if (!canPay(pendant, costs)) {
                if (ArcaneGunsmith.debug()) {
                    ArcaneGunsmith.LOG.info("[arcane_gunsmith] skip cast: not enough vis, need {} {}, pendant has {}",
                            total, describe(costs), describeVis(pendant));
                }
                return false;
            }
            pay(pendant, costs);
        }
        SpellEngine.execute(caster, pendant, spell, List.of(SpellTarget.origin(caster)), pre.power());
        if (ArcaneGunsmith.debug()) {
            ArcaneGunsmith.LOG.info("[arcane_gunsmith] cast tier={} spell={} cost={} {}, after={}",
                    pendantItem.tier().id(), spell, total, describe(costs), describeVis(pendant));
        }
        return true;
    }

    public static Map<ResourceKey<IAspect>, Integer> costs(PendantTier tier, float baseVisCost, SpellSummary summary,
                                                          HolderLookup.Provider registries) {
        int base = Math.round(baseVisCost * 100.0F);
        if (base <= 0) {
            return Map.of();
        }
        Map<ResourceKey<IAspect>, Integer> split = WandVisHelper.primalSplit(base, FocusItems.aspects(summary, registries));
        Map<ResourceKey<IAspect>, Integer> costs = new LinkedHashMap<>();
        for (Map.Entry<ResourceKey<IAspect>, Integer> entry : split.entrySet()) {
            int scaled = Math.round(entry.getValue() * tier.factorFor(entry.getKey()));
            if (scaled > 0) {
                costs.put(entry.getKey(), scaled);
            }
        }
        return costs;
    }

    public static Map<ResourceKey<IAspect>, Integer> computeCosts(PendantTier tier, Spell spell, ItemStack focus,
                                                                  HolderLookup.Provider registries, Player player) {
        if (spell == null || spell.isEmpty()) {
            return Map.of();
        }
        FocusTier focusTier = Spells.tierOf(focus).orElse(null);
        if (focusTier == null) {
            return Map.of();
        }
        SpellSummary summary = Spells.analyze(spell, focusTier, registries, player);
        if (!summary.valid()) {
            return Map.of();
        }
        return costs(tier, summary.vis(), summary, registries);
    }

    public static boolean canPay(ItemStack pendant, Map<ResourceKey<IAspect>, Integer> costs) {
        for (Map.Entry<ResourceKey<IAspect>, Integer> entry : costs.entrySet()) {
            if (TieredPendantItem.vis(pendant, entry.getKey()) < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    public static void pay(ItemStack pendant, Map<ResourceKey<IAspect>, Integer> costs) {
        for (Map.Entry<ResourceKey<IAspect>, Integer> entry : costs.entrySet()) {
            int current = TieredPendantItem.vis(pendant, entry.getKey());
            TieredPendantItem.storeVis(pendant, entry.getKey(), Math.max(0, current - entry.getValue()));
        }
    }

    public static int total(Map<ResourceKey<IAspect>, Integer> costs) {
        int total = 0;
        for (int value : costs.values()) {
            total += value;
        }
        return total;
    }

    public static String describe(Map<ResourceKey<IAspect>, Integer> costs) {
        StringBuilder sb = new StringBuilder("{");
        costs.forEach((aspect, amount) -> sb.append(aspect.location().getPath()).append('=').append(amount).append(' '));
        return sb.append('}').toString();
    }

    public static String describeVis(ItemStack pendant) {
        StringBuilder sb = new StringBuilder("{");
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            sb.append(aspect.location().getPath()).append('=').append(TieredPendantItem.vis(pendant, aspect)).append(' ');
        }
        return sb.append('}').toString();
    }
}
