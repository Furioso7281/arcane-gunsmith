package dev.xkmc.arcanegunsmith.content;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.content.taint.item.EssentiaCrystalFactory;
import com.leclowndu93150.thaumaturge.server.command.SpellPartArguments;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import dev.xkmc.arcanegunsmith.ArcaneGunsmith;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Debug/admin commands for the tiered pendants:
 * {@code /arcane_gunsmith info|vis|tier|fillvis|config|equip|cast|color|socket|cost|castsim|castsimempty|testcast|regensim|gunfiresim|recipe|checkrecipe}.
 */
public final class PendantCommands {
    private PendantCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("arcane_gunsmith")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("info").executes(ctx -> info(ctx.getSource())))
                .then(Commands.literal("vis").executes(ctx -> vis(ctx.getSource())))
                .then(Commands.literal("tier").executes(ctx -> tier(ctx.getSource())))
                .then(Commands.literal("fillvis")
                        .executes(ctx -> fillvis(ctx.getSource(), -1))
                        .then(Commands.argument("vis", IntegerArgumentType.integer(0, 1_000_000))
                                .executes(ctx -> fillvis(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "vis")))))
                .then(Commands.literal("config")
                        .executes(ctx -> config(ctx.getSource()))
                        .then(Commands.literal("regen")
                                .then(Commands.argument("perSecond", IntegerArgumentType.integer(AGConfig.MIN_REGEN_PER_SECOND, AGConfig.MAX_REGEN_PER_SECOND))
                                        .executes(ctx -> setRegen(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "perSecond")))))
                        .then(Commands.literal("reset").executes(ctx -> resetConfig(ctx.getSource()))))
                .then(Commands.literal("equip").executes(ctx -> equip(ctx.getSource())))
                .then(Commands.literal("cast").executes(ctx -> cast(ctx.getSource())))
                .then(Commands.literal("color")
                        .then(Commands.argument("spell", StringArgumentType.greedyString())
                                .executes(ctx -> color(ctx.getSource(), StringArgumentType.getString(ctx, "spell")))))
                .then(Commands.literal("socket")
                        .then(Commands.argument("spell", StringArgumentType.greedyString())
                                .executes(ctx -> socket(ctx.getSource(), StringArgumentType.getString(ctx, "spell")))))
                .then(Commands.literal("cost")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .then(Commands.argument("spell", StringArgumentType.greedyString())
                                        .executes(ctx -> cost(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "tier"),
                                                StringArgumentType.getString(ctx, "spell"))))))
                .then(Commands.literal("castsim")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .then(Commands.argument("spell", StringArgumentType.greedyString())
                                        .executes(ctx -> castsim(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "tier"),
                                                StringArgumentType.getString(ctx, "spell"), true)))))
                .then(Commands.literal("castsimempty")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .then(Commands.argument("spell", StringArgumentType.greedyString())
                                        .executes(ctx -> castsim(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "tier"),
                                                StringArgumentType.getString(ctx, "spell"), false)))))
                .then(Commands.literal("testcast")
                        .then(Commands.argument("spell", StringArgumentType.greedyString())
                                .executes(ctx -> testcast(ctx.getSource(), StringArgumentType.getString(ctx, "spell")))))
                .then(Commands.literal("regensim")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 3600))
                                        .executes(ctx -> regensim(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "tier"),
                                                IntegerArgumentType.getInteger(ctx, "seconds"))))))
                .then(Commands.literal("gunfiresim").executes(ctx -> gunfiresim(ctx.getSource())))
                .then(Commands.literal("recipe").executes(ctx -> recipe(ctx.getSource())))
                .then(Commands.literal("checkrecipe")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .executes(ctx -> checkrecipe(ctx.getSource(), StringArgumentType.getString(ctx, "tier"))))));
    }

    // ------------------------------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------------------------------

    private static ICurioStacksHandler slotHandler(ServerPlayer player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(handler -> handler.getStacksHandler(TieredPendantItem.SOCKET_ID))
                .orElse(null);
    }

    private static ItemStack pendantOf(CommandSourceStack source) {
        Entity entity = source.getEntity();
        if (entity instanceof ServerPlayer player) {
            ItemStack equipped = PendantCasting.equippedPendant(player);
            return equipped.isEmpty() ? player.getMainHandItem() : equipped;
        }
        if (entity instanceof LivingEntity living) {
            return living.getMainHandItem();
        }
        return ItemStack.EMPTY;
    }

    private static PendantTier tierArg(String arg) {
        return PendantTier.byId(arg);
    }

    private static Spell parse(CommandSourceStack source, String spec) throws CommandSyntaxException {
        Spell spell = SpellPartArguments.chain(spec, source.registryAccess());
        return spell == null || spell.isEmpty() ? null : spell;
    }

    private static ItemStack focusWithSpell(CommandSourceStack source, String spec) throws CommandSyntaxException {
        Spell spell = parse(source, spec);
        if (spell == null) {
            return ItemStack.EMPTY;
        }
        Item focusItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "focus_1"));
        if (focusItem == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack focus = new ItemStack(focusItem);
        Spells.setSpell(focus, spell);
        return focus;
    }

    private static ItemStack pendantWithSpell(CommandSourceStack source, String tierId, String spec) throws CommandSyntaxException {
        PendantTier tier = tierArg(tierId);
        if (tier == null) {
            return ItemStack.EMPTY;
        }
        ItemStack focus = focusWithSpell(source, spec);
        if (focus.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack pendant = AGItems.stack(tier);
        ((TieredPendantItem) pendant.getItem()).socketFocus(pendant, focus);
        return pendant;
    }

    private static String visText(ItemStack pendant) {
        StringBuilder sb = new StringBuilder();
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            sb.append(aspect.location().getPath()).append('=')
                    .append(TieredPendantItem.vis(pendant, aspect) / 100).append(' ');
        }
        sb.append("(of ").append(TieredPendantItem.maxCentivis(pendant) / 100).append(" each)");
        return sb.toString();
    }

    private static String tierText(PendantTier tier) {
        StringBuilder sb = new StringBuilder();
        sb.append(tier.id()).append(" cap=").append(tier.maxVis()).append("/aspect")
                .append(" cost=").append(Math.round(tier.costFactor() * 100)).append('%')
                .append(" regen=").append(Math.round(tier.regenFactor() * 100)).append('%');
        if (tier.specialAspect() != null) {
            sb.append(" special=").append(tier.specialAspect().location().getPath())
                    .append('@').append(Math.round(tier.specialCostFactor() * 100)).append('%');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------------------------------
    // commands
    // ------------------------------------------------------------------------------------------

    private static int info(CommandSourceStack source) {
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof TieredPendantItem item)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        ItemStack focus = TieredPendantItem.socketed(pendant);
        Spell spell = focus.isEmpty() ? null : Spells.spellOf(focus);
        source.sendSuccess(() -> Component.literal("tier=" + item.tier().id()
                + " focus=" + (focus.isEmpty() ? "<none>" : BuiltInRegistries.ITEM.getKey(focus.getItem()).toString())
                + " spell=" + (spell == null ? "<none>" : (spell.isEmpty() ? "<empty>" : spell.toString()))), false);
        return 1;
    }

    private static int vis(CommandSourceStack source) {
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof TieredPendantItem item)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("tier=" + tierText(item.tier())
                + " configuredRegen=" + AGConfig.regenPerSecond() + "/s"), false);
        source.sendSuccess(() -> Component.literal(visText(pendant)), false);
        return 1;
    }

    private static int tier(CommandSourceStack source) {
        ItemStack pendant = pendantOf(source);
        if (pendant.getItem() instanceof TieredPendantItem item) {
            source.sendSuccess(() -> Component.literal(tierText(item.tier())), false);
            return 1;
        }
        for (PendantTier tier : PendantTier.values()) {
            source.sendSuccess(() -> Component.literal(tierText(tier)), false);
        }
        return 1;
    }

    private static int fillvis(CommandSourceStack source, int requested) {
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof TieredPendantItem item)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        int max = item.tier().maxVis();
        int value = requested < 0 ? max : Math.min(Math.max(0, requested), max);
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            TieredPendantItem.storeVis(pendant, aspect, value * 100);
        }
        source.sendSuccess(() -> Component.literal("vis set to " + value + "/" + max + " per aspect"), false);
        return 1;
    }

    private static int config(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("visRegenPerSecond=" + AGConfig.regenPerSecond()
                + " (range " + AGConfig.MIN_REGEN_PER_SECOND + ".." + AGConfig.MAX_REGEN_PER_SECOND
                + ", file config/arcane_gunsmith-common.toml)"), false);
        return 1;
    }

    private static int setRegen(CommandSourceStack source, int perSecond) {
        int applied = AGConfig.setRegenPerSecond(perSecond);
        source.sendSuccess(() -> Component.literal("visRegenPerSecond=" + applied + " (saved to the config file)"), false);
        return 1;
    }

    private static int resetConfig(CommandSourceStack source) {
        AGConfig.reset();
        source.sendSuccess(() -> Component.literal("visRegenPerSecond reset to " + AGConfig.DEFAULT_REGEN_PER_SECOND), false);
        return 1;
    }

    private static int equip(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof TieredPendantItem)) {
            source.sendFailure(Component.literal("Hold a gunsmith pendant in your main hand first"));
            return 0;
        }
        ICurioStacksHandler handler = slotHandler(player);
        if (handler == null) {
            source.sendFailure(Component.literal("Curio slot '" + TieredPendantItem.SOCKET_ID + "' is not registered"));
            return 0;
        }
        handler.getStacks().setStackInSlot(0, held.copy());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        source.sendSuccess(() -> Component.literal("Equipped the pendant into curio slot '" + TieredPendantItem.SOCKET_ID + "'"), false);
        return 1;
    }

    private static int cast(CommandSourceStack source) {
        Entity entity = source.getEntity();
        if (!(entity instanceof LivingEntity caster)) {
            source.sendFailure(Component.literal("Run via /execute as <living entity> ..."));
            return 0;
        }
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof TieredPendantItem)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        boolean done = PendantCasting.cast(caster, pendant);
        source.sendSuccess(() -> Component.literal("cast=" + done + " " + visText(pendant)), false);
        return done ? 1 : 0;
    }

    private static int color(CommandSourceStack source, String spec) throws CommandSyntaxException {
        Spell spell = parse(source, spec);
        if (spell == null) {
            source.sendFailure(Component.literal("Empty spell: " + spec));
            return 0;
        }
        int color = Spells.color(source.registryAccess(), spell) & 0xFFFFFF;
        source.sendSuccess(() -> Component.literal("spell=" + spell + " color=#" + String.format("%06X", color)), false);
        return 1;
    }

    private static int socket(CommandSourceStack source, String spec) throws CommandSyntaxException {
        ItemStack focus = focusWithSpell(source, spec);
        if (focus.isEmpty()) {
            source.sendFailure(Component.literal("Failed to build a test focus for: " + spec));
            return 0;
        }
        ItemStack pendant = AGItems.stack(PendantTier.COMMON);
        ((TieredPendantItem) pendant.getItem()).socketFocus(pendant, focus);
        Spell spell = Spells.spellOf(focus);
        source.sendSuccess(() -> Component.literal("tier=common_pendant spell="
                + (spell == null ? "<none>" : spell.toString()) + " color=#"
                + String.format("%06X", spell == null || spell.isEmpty() ? 0xFFFFFF : Spells.color(source.registryAccess(), spell) & 0xFFFFFF)), false);
        return 1;
    }

    private static int cost(CommandSourceStack source, String tierId, String spec) throws CommandSyntaxException {
        PendantTier tier = tierArg(tierId);
        if (tier == null) {
            source.sendFailure(Component.literal("Unknown tier: " + tierId));
            return 0;
        }
        ItemStack focus = focusWithSpell(source, spec);
        Spell spell = focus.isEmpty() ? null : Spells.spellOf(focus);
        if (spell == null || spell.isEmpty()) {
            source.sendFailure(Component.literal("Failed to build a test spell for: " + spec));
            return 0;
        }
        Map<ResourceKey<IAspect>, Integer> costs = PendantCasting.computeCosts(tier, spell, focus, source.registryAccess(), null);
        source.sendSuccess(() -> Component.literal(tierText(tier) + " costs=" + PendantCasting.describe(costs)
                + " total=" + PendantCasting.total(costs) + " centivis"), false);
        return 1;
    }

    private static int castsim(CommandSourceStack source, String tierId, String spec, boolean fill) throws CommandSyntaxException {
        Entity executor = source.getEntity();
        if (!(executor instanceof LivingEntity caster)) {
            source.sendFailure(Component.literal("Run via /execute as <living entity> ..."));
            return 0;
        }
        ItemStack pendant = pendantWithSpell(source, tierId, spec);
        if (pendant.isEmpty()) {
            source.sendFailure(Component.literal("Unknown tier or spell: " + tierId + " / " + spec));
            return 0;
        }
        if (fill) {
            TieredPendantItem.fillVis(pendant);
        } else {
            TieredPendantItem.clearVis(pendant);
        }
        String before = visText(pendant);
        boolean done = PendantCasting.cast(caster, pendant);
        source.sendSuccess(() -> Component.literal("cast=" + done + " before[" + before + "] after[" + visText(pendant) + "]"), false);
        return done ? 1 : 0;
    }

    private static int testcast(CommandSourceStack source, String spec) throws CommandSyntaxException {
        Entity entity = source.getEntity();
        if (!(entity instanceof LivingEntity caster)) {
            source.sendFailure(Component.literal("Run via /execute as <living entity> ..."));
            return 0;
        }
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof TieredPendantItem item)) {
            source.sendFailure(Component.literal("Hold a gunsmith pendant, or equip one in the curio slot first"));
            return 0;
        }
        ItemStack focus = focusWithSpell(source, spec);
        if (focus.isEmpty()) {
            source.sendFailure(Component.literal("Failed to build the test spell"));
            return 0;
        }
        item.socketFocus(pendant, focus);
        String before = visText(pendant);
        boolean done = PendantCasting.cast(caster, pendant);
        source.sendSuccess(() -> Component.literal("socketed '" + spec + "' cast=" + done + " before[" + before + "] after[" + visText(pendant) + "]"), false);
        return done ? 1 : 0;
    }

    private static int regensim(CommandSourceStack source, String tierId, int seconds) {
        PendantTier tier = tierArg(tierId);
        if (tier == null) {
            source.sendFailure(Component.literal("Unknown tier: " + tierId));
            return 0;
        }
        ItemStack pendant = AGItems.stack(tier);
        TieredPendantItem.clearVis(pendant);
        int perSecond = tier.regenCentivisPerSecond(AGConfig.regenPerSecond());
        for (int i = 0; i < seconds; i++) {
            ((TieredPendantItem) pendant.getItem()).regenerate(pendant, perSecond);
        }
        String text = visText(pendant);
        source.sendSuccess(() -> Component.literal("regensim " + tierId + " " + seconds + "s at " + perSecond
                + " centivis/s (config " + AGConfig.regenPerSecond() + "/s) -> " + text), false);
        return 1;
    }

    private static int gunfiresim(CommandSourceStack source) {
        Entity executor = source.getEntity();
        if (!(executor instanceof LivingEntity shooter)) {
            source.sendFailure(Component.literal("Run via /execute as <living entity> ..."));
            return 0;
        }
        NeoForge.EVENT_BUS.post(new GunFirePostEvent(shooter, ItemStack.EMPTY, LogicalSide.SERVER));
        source.sendSuccess(() -> Component.literal("Posted GunFirePostEvent for " + shooter.getName().getString()), false);
        return 1;
    }

    private static int recipe(CommandSourceStack source) {
        int present = 0;
        StringBuilder missing = new StringBuilder();
        for (PendantTier tier : PendantTier.values()) {
            boolean ok = source.getServer().getRecipeManager().byKey(ArcaneGunsmith.id(tier.id())).isPresent();
            if (ok) {
                present++;
            } else {
                missing.append(tier.id()).append(' ');
            }
        }
        int finalPresent = present;
        source.sendSuccess(() -> Component.literal("tier recipes present=" + finalPresent + "/" + PendantTier.values().length
                + (missing.length() == 0 ? "" : " missing=" + missing)), false);
        return present == PendantTier.values().length ? 1 : 0;
    }

    private static int checkrecipe(CommandSourceStack source, String tierId) {
        PendantTier tier = tierArg(tierId);
        if (tier == null) {
            source.sendFailure(Component.literal("Unknown tier: " + tierId));
            return 0;
        }
        ItemStack[] grid = gridFor(source, tier);
        if (grid == null) {
            source.sendFailure(Component.literal("Could not build the test grid for " + tierId));
            return 0;
        }
        List<ItemStack> items = new ArrayList<>(Arrays.asList(grid));
        CraftingInput input = CraftingInput.of(3, 3, items);
        ServerLevel level = source.getLevel();
        Optional<RecipeHolder<CraftingRecipe>> match = source.getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, level);
        if (match.isEmpty()) {
            source.sendFailure(Component.literal("No recipe matched the grid for " + tierId));
            return 0;
        }
        RecipeHolder<CraftingRecipe> holder = match.get();
        ItemStack result = holder.value().assemble(input, source.registryAccess());
        source.sendSuccess(() -> Component.literal("tier=" + tierId + " matched=" + holder.id()
                + " result=" + BuiltInRegistries.ITEM.getKey(result.getItem())
                + " expected=" + BuiltInRegistries.ITEM.getKey(AGItems.stack(tier).getItem())), false);
        return 1;
    }

    /** Standard 3x3 grid: corners C, edge midpoints E, centre N; the supreme pendant uses a unique layout. */
    private static ItemStack[] gridFor(CommandSourceStack source, PendantTier tier) {
        if (tier == PendantTier.SUPREME) {
            return new ItemStack[]{
                    AGItems.stack(PendantTier.GALE), AGItems.stack(PendantTier.TIDE), AGItems.stack(PendantTier.FLAME),
                    new ItemStack(Items.NETHER_STAR), AGItems.stack(PendantTier.VOID), new ItemStack(Items.NETHER_STAR),
                    AGItems.stack(PendantTier.EARTH), AGItems.stack(PendantTier.ORDER), AGItems.stack(PendantTier.CHAOS)
            };
        }
        var provider = source.registryAccess();
        ItemStack c;
        ItemStack e;
        ItemStack n;
        switch (tier) {
            case CRUDE -> {
                c = new ItemStack(item("thaumaturge", "plank_greatwood"));
                e = new ItemStack(Items.COPPER_INGOT);
                n = new ItemStack(Items.IRON_INGOT);
            }
            case COMMON -> {
                c = new ItemStack(item("thaumaturge", "quicksilver"));
                e = new ItemStack(Items.GOLD_INGOT);
                n = AGItems.stack(PendantTier.CRUDE);
            }
            case FLAME, EARTH, GALE, TIDE, ORDER, CHAOS -> {
                ResourceKey<IAspect> aspect = switch (tier) {
                    case FLAME -> TTAspects.IGNIS;
                    case EARTH -> TTAspects.TERRA;
                    case GALE -> TTAspects.AER;
                    case TIDE -> TTAspects.AQUA;
                    case ORDER -> TTAspects.ORDO;
                    default -> TTAspects.PERDITIO;
                };
                c = EssentiaCrystalFactory.of(provider, aspect);
                e = switch (tier) {
                    case FLAME -> new ItemStack(Items.BLAZE_ROD);
                    case EARTH -> new ItemStack(Items.EMERALD);
                    case GALE -> new ItemStack(Items.FEATHER);
                    case TIDE -> new ItemStack(Items.KELP);
                    case ORDER -> new ItemStack(Items.QUARTZ);
                    default -> new ItemStack(Items.ROTTEN_FLESH);
                };
                n = new ItemStack(Items.ENDER_EYE);
            }
            case ARCANE -> {
                c = new ItemStack(Items.GHAST_TEAR);
                e = new ItemStack(item("thaumaturge", "ingot_thaumium"));
                n = AGItems.stack(PendantTier.COMMON);
            }
            case VOID -> {
                c = new ItemStack(Items.ECHO_SHARD);
                e = new ItemStack(item("thaumaturge", "void_seed"));
                n = AGItems.stack(PendantTier.ARCANE);
            }
            case ORIGIN -> {
                c = new ItemStack(item("thaumaturge", "ingot_void"));
                e = new ItemStack(item("thaumaturge", "eldritch_eye"));
                n = AGItems.stack(PendantTier.VOID);
            }
            default -> {
                return null;
            }
        }
        if (c.isEmpty() || e.isEmpty() || n.isEmpty()) {
            return null;
        }
        return new ItemStack[]{
                c, e, c,
                e, n, e,
                c, e, c
        };
    }

    private static Item item(String namespace, String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }
}
