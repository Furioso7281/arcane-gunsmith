package dev.xkmc.arcanegunsmith.content;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.casters.FocusCaster;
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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.LogicalSide;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.List;
import java.util.Map;

/**
 * Vis-gated spell casting on gun shots.
 *
 * <p>On every successful shot (server half of {@link GunFirePostEvent}) the spell inscribed in the
 * pendant's socketed focus is analyzed, its vis cost is split into primal aspects, and the cost is
 * paid from the pendant's own vis pool. If the pool cannot cover the cost, nothing is consumed and
 * nothing is cast - the shot itself still happens normally.
 *
 * <p>The cost pipeline mirrors Thaumaturge's own {@code SpellCasting#cast}:
 * {@code SpellEngine.firePre} -> {@code WandVisHelper.primalSplit} -> {@code WandVisHelper.payCosts}
 * -> {@code SpellEngine.execute}. The cap's per-aspect cost modifier is applied inside
 * {@code payCosts}, therefore {@link GunsmithPendantItem#visCostFactor} only returns the base 1.0.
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
                .flatMap(handler -> handler.findFirstCurio(stack -> stack.getItem() == AGItems.GUNSMITH_PENDANT.get()))
                .map(SlotResult::stack)
                .orElse(ItemStack.EMPTY);
    }

    /**
     * @return true if a spell was actually cast and paid for; false if skipped (no focus, no spell,
     * invalid spell, cancelled by an event, or not enough vis - in the last case nothing is consumed)
     */
    public static boolean cast(LivingEntity caster, ItemStack pendant) {
        if (pendant.isEmpty() || !(pendant.getItem() instanceof FocusCaster ccaster)) {
            return false;
        }
        ItemStack focus = ccaster.socketedFocus(pendant);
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
        FocusTier tier = Spells.tierOf(focus).orElse(null);
        if (tier == null) {
            return false;
        }
        Player player = caster instanceof Player p ? p : null;
        SpellSummary summary = Spells.analyze(spell, tier, level.registryAccess(), player);
        if (!summary.valid()) {
            if (ArcaneGunsmith.debug()) {
                ArcaneGunsmith.LOG.info("[arcane_gunsmith] skip cast: invalid spell ({})", summary);
            }
            return false;
        }
        float power = 1.0F;
        float visFactor = ccaster.visCostFactor(pendant, player, false);
        SpellCastEvent.Pre pre = SpellEngine.firePre(caster, pendant, spell, power, summary.vis() * visFactor);
        if (pre.isCanceled()) {
            return false;
        }
        int centivis = Math.max(0, Math.round(pre.visCost() * 100.0F));
        boolean creative = player != null && player.getAbilities().instabuild;
        if (centivis > 0 && !creative) {
            Map<ResourceKey<IAspect>, Integer> costs = WandVisHelper.primalSplit(
                    centivis, FocusItems.aspects(summary, level.registryAccess()));
            if (!WandVisHelper.payCosts(pendant, player, costs, true, false)) {
                if (ArcaneGunsmith.debug()) {
                    ArcaneGunsmith.LOG.info("[arcane_gunsmith] skip cast: not enough vis, need {} centivis {}, pendant has {}",
                            centivis, describe(costs), describeVis(pendant));
                }
                return false;
            }
        }
        SpellEngine.execute(caster, pendant, spell, List.of(SpellTarget.origin(caster)), pre.power());
        if (ArcaneGunsmith.debug()) {
            ArcaneGunsmith.LOG.info("[arcane_gunsmith] cast spell={} cost={} centivis, after={}",
                    spell, centivis, describeVis(pendant));
        }
        return true;
    }

    private static String describe(Map<ResourceKey<IAspect>, Integer> costs) {
        StringBuilder sb = new StringBuilder("{");
        costs.forEach((aspect, amount) -> sb.append(aspect.location().getPath()).append('=').append(amount).append(' '));
        return sb.append('}').toString();
    }

    private static String describeVis(ItemStack pendant) {
        StringBuilder sb = new StringBuilder("{");
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            sb.append(aspect.location().getPath()).append('=').append(GunsmithPendantItem.vis(pendant, aspect)).append(' ');
        }
        return sb.append('}').toString();
    }
}
