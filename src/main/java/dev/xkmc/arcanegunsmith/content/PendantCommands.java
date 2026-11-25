package dev.xkmc.arcanegunsmith.content;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.server.command.SpellPartArguments;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import dev.xkmc.arcanegunsmith.ArcaneGunsmith;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/**
 * Debug/admin commands:
 * {@code /arcane_gunsmith info|vis|fillvis|parts|config|equip|cast|color|socket|assemble|castsim|castsimempty|testcast|gunfiresim|recipe}.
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
                .then(Commands.literal("parts").executes(ctx -> parts(ctx.getSource())))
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
                .then(Commands.literal("assemble")
                        .then(Commands.argument("cap", ResourceLocationArgument.id())
                                .then(Commands.argument("rod", ResourceLocationArgument.id())
                                        .executes(ctx -> assemble(ctx.getSource(),
                                                ResourceLocationArgument.getId(ctx, "cap"),
                                                ResourceLocationArgument.getId(ctx, "rod"))))))
                .then(Commands.literal("castsim")
                        .then(Commands.argument("spell", StringArgumentType.greedyString())
                                .executes(ctx -> castsim(ctx.getSource(), StringArgumentType.getString(ctx, "spell"), true))))
                .then(Commands.literal("castsimempty")
                        .then(Commands.argument("spell", StringArgumentType.greedyString())
                                .executes(ctx -> castsim(ctx.getSource(), StringArgumentType.getString(ctx, "spell"), false))))
                .then(Commands.literal("testcast")
                        .then(Commands.argument("spell", StringArgumentType.greedyString())
                                .executes(ctx -> testcast(ctx.getSource(), StringArgumentType.getString(ctx, "spell")))))
                .then(Commands.literal("regensim")
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 3600))
                                .executes(ctx -> regensim(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "seconds")))))
                .then(Commands.literal("gunfiresim").executes(ctx -> gunfiresim(ctx.getSource())))
                .then(Commands.literal("recipe").executes(ctx -> recipe(ctx.getSource()))));
    }

    private static ICurioStacksHandler slotHandler(ServerPlayer player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(handler -> handler.getStacksHandler(GunsmithPendantItem.SOCKET_ID))
                .orElse(null);
    }

    private static ItemStack handOrCurio(ServerPlayer player) {
        ItemStack equipped = PendantCasting.equippedPendant(player);
        return equipped.isEmpty() ? player.getMainHandItem() : equipped;
    }

    /**
     * Pendant used by most admin commands: players prefer the curio slot; any other living entity
     * (e.g. an armor stand holding one) uses its main hand, which makes headless verification possible.
     */
    private static ItemStack pendantOf(CommandSourceStack source) {
        Entity entity = source.getEntity();
        if (entity instanceof ServerPlayer player) {
            return handOrCurio(player);
        }
        if (entity instanceof LivingEntity living) {
            return living.getMainHandItem();
        }
        return ItemStack.EMPTY;
    }

    private static Spell parse(CommandSourceStack source, String spec) throws CommandSyntaxException {
        Spell spell = SpellPartArguments.chain(spec, source.registryAccess());
        return spell == null || spell.isEmpty() ? null : spell;
    }

    /** Builds a fresh pendant with a synthetic focus carrying the parsed spell (no player needed). */
    private static ItemStack pendantWithSpell(CommandSourceStack source, String spec) throws CommandSyntaxException {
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
        ItemStack pendant = new ItemStack(AGItems.GUNSMITH_PENDANT.get());
        ((GunsmithPendantItem) pendant.getItem()).socketFocus(pendant, focus);
        return pendant;
    }

    private static int info(CommandSourceStack source) throws CommandSyntaxException {
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof GunsmithPendantItem)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        ItemStack focus = GunsmithPendantItem.socketed(pendant);
        Spell spell = focus.isEmpty() ? null : Spells.spellOf(focus);
        source.sendSuccess(() -> Component.literal("pendant=" + BuiltInRegistries.ITEM.getKey(pendant.getItem())
                + " focus=" + (focus.isEmpty() ? "<none>" : BuiltInRegistries.ITEM.getKey(focus.getItem()).toString())
                + " spell=" + (spell == null ? "<none>" : (spell.isEmpty() ? "<empty>" : spell.toString()))), false);
        return 1;
    }

    private static int vis(CommandSourceStack source) throws CommandSyntaxException {
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof GunsmithPendantItem)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        int max = GunsmithPendantItem.maxCentivis(pendant);
        source.sendSuccess(() -> Component.literal("capacity=" + (max / 100) + " vis/aspect regen="
                + AGConfig.regenPerSecond() + "/s"), false);
        source.sendSuccess(() -> Component.literal(visText(pendant)), false);
        return 1;
    }

    private static String visText(ItemStack pendant) {
        StringBuilder sb = new StringBuilder();
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            sb.append(aspect.location().getPath()).append('=')
                    .append(GunsmithPendantItem.vis(pendant, aspect) / 100).append(' ');
        }
        sb.append("(of ").append(GunsmithPendantItem.maxCentivis(pendant) / 100).append(" each)");
        return sb.toString();
    }

    private static int parts(CommandSourceStack source) throws CommandSyntaxException {
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof GunsmithPendantItem)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        WandParts parts = GunsmithPendantItem.parts(pendant);
        var caps = source.registryAccess().registryOrThrow(WandCap.REGISTRY_KEY);
        var rods = source.registryAccess().registryOrThrow(WandRod.REGISTRY_KEY);
        ResourceLocation capId = caps.getKey(parts.cap());
        ResourceLocation rodId = rods.getKey(parts.rod());
        source.sendSuccess(() -> Component.literal("cap=" + capId + " rod=" + rodId
                + " capacity=" + (GunsmithPendantItem.maxCentivis(pendant) / 100) + " vis/aspect"), false);
        return 1;
    }

    private static int fillvis(CommandSourceStack source, int requested) throws CommandSyntaxException {
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof GunsmithPendantItem)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        int max = GunsmithPendantItem.maxCentivis(pendant) / 100;
        int value = requested < 0 ? max : Math.min(Math.max(0, requested), max);
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            WandVisHelper.storeVis(pendant, aspect, value * 100);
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
        if (!(held.getItem() instanceof GunsmithPendantItem)) {
            source.sendFailure(Component.literal("Hold a gunsmith pendant in your main hand first"));
            return 0;
        }
        ICurioStacksHandler handler = slotHandler(player);
        if (handler == null) {
            source.sendFailure(Component.literal("Curio slot '" + GunsmithPendantItem.SOCKET_ID + "' is not registered"));
            return 0;
        }
        handler.getStacks().setStackInSlot(0, held.copy());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        source.sendSuccess(() -> Component.literal("Equipped the pendant into curio slot '" + GunsmithPendantItem.SOCKET_ID + "'"), false);
        return 1;
    }

    private static int cast(CommandSourceStack source) throws CommandSyntaxException {
        Entity entity = source.getEntity();
        if (!(entity instanceof LivingEntity caster)) {
            source.sendFailure(Component.literal("Run via /execute as <living entity> ..."));
            return 0;
        }
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof GunsmithPendantItem)) {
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
        ItemStack pendant = pendantWithSpell(source, spec);
        if (pendant.isEmpty()) {
            source.sendFailure(Component.literal("Failed to build a test pendant for: " + spec));
            return 0;
        }
        ItemStack focus = GunsmithPendantItem.socketed(pendant);
        Spell spell = focus.isEmpty() ? null : Spells.spellOf(focus);
        source.sendSuccess(() -> Component.literal("pendant=" + BuiltInRegistries.ITEM.getKey(pendant.getItem())
                + " focus=" + (focus.isEmpty() ? "<none>" : BuiltInRegistries.ITEM.getKey(focus.getItem()).toString())
                + " spell=" + (spell == null ? "<none>" : spell.toString())
                + " color=#" + String.format("%06X", spell == null || spell.isEmpty() ? 0xFFFFFF : Spells.color(source.registryAccess(), spell) & 0xFFFFFF)), false);
        return 1;
    }

    private static int assemble(CommandSourceStack source, ResourceLocation capId, ResourceLocation rodId) throws CommandSyntaxException {
        ItemStack pendant = pendantOf(source);
        if (!(pendant.getItem() instanceof GunsmithPendantItem)) {
            source.sendFailure(Component.literal("No gunsmith pendant found (hand or curio slot)"));
            return 0;
        }
        var caps = source.registryAccess().registryOrThrow(WandCap.REGISTRY_KEY);
        var rods = source.registryAccess().registryOrThrow(WandRod.REGISTRY_KEY);
        WandCap cap = caps.get(capId);
        WandRod rod = rods.get(rodId);
        if (cap == null) {
            source.sendFailure(Component.literal("Unknown wand cap: " + capId));
            return 0;
        }
        if (rod == null) {
            source.sendFailure(Component.literal("Unknown wand rod: " + rodId));
            return 0;
        }
        pendant.set(TTDataComponents.WAND_PARTS.get(), new WandParts(cap, rod, rod.staff()));
        int max = GunsmithPendantItem.maxCentivis(pendant);
        for (ResourceKey<IAspect> aspect : TTAspects.PRIMALS) {
            if (GunsmithPendantItem.vis(pendant, aspect) > max) {
                WandVisHelper.storeVis(pendant, aspect, max);
            }
        }
        source.sendSuccess(() -> Component.literal("assembled cap=" + capId + " rod=" + rodId
                + " capacity=" + (max / 100) + " vis/aspect, vis=" + visText(pendant)), false);
        return 1;
    }

    private static ResourceLocation idOrDefault(String arg) {
        return arg.contains(":") ? ResourceLocation.parse(arg)
                : ResourceLocation.fromNamespaceAndPath("thaumaturge", arg);
    }

    private static int castsim(CommandSourceStack source, String spec, boolean fill) throws CommandSyntaxException {
        Entity executor = source.getEntity();
        if (!(executor instanceof LivingEntity caster)) {
            source.sendFailure(Component.literal("Run via /execute as <living entity> ..."));
            return 0;
        }
        ItemStack pendant = pendantWithSpell(source, spec);
        if (pendant.isEmpty()) {
            source.sendFailure(Component.literal("Failed to build a test pendant for: " + spec));
            return 0;
        }
        if (fill) {
            GunsmithPendantItem.fillVis(pendant);
        } else {
            GunsmithPendantItem.clearVis(pendant);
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
        if (!(pendant.getItem() instanceof GunsmithPendantItem)) {
            source.sendFailure(Component.literal("Hold a gunsmith pendant, or equip one in the curio slot first"));
            return 0;
        }
        ItemStack built = pendantWithSpell(source, spec);
        if (built.isEmpty()) {
            source.sendFailure(Component.literal("Failed to socket the test spell"));
            return 0;
        }
        ((GunsmithPendantItem) pendant.getItem()).socketFocus(pendant, GunsmithPendantItem.socketed(built));
        String before = visText(pendant);
        boolean done = PendantCasting.cast(caster, pendant);
        source.sendSuccess(() -> Component.literal("socketed '" + spec + "' cast=" + done + " before[" + before + "] after[" + visText(pendant) + "]"), false);
        return done ? 1 : 0;
    }

    private static int regensim(CommandSourceStack source, int seconds) {
        ItemStack pendant = new ItemStack(AGItems.GUNSMITH_PENDANT.get());
        GunsmithPendantItem.clearVis(pendant);
        int regen = AGConfig.regenPerSecond();
        for (int i = 0; i < seconds; i++) {
            GunsmithPendantItem.addVis(pendant, regen);
        }
        String text = visText(pendant);
        source.sendSuccess(() -> Component.literal("regensim " + seconds + "s at " + regen + "/s -> " + text), false);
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
        boolean present = source.getServer().getRecipeManager().byKey(ArcaneGunsmith.id("gunsmith_pendant")).isPresent();
        boolean assembly = source.getServer().getRecipeManager().byKey(ArcaneGunsmith.id("pendant_assembly")).isPresent();
        boolean tagged = new ItemStack(AGItems.GUNSMITH_PENDANT.get())
                .is(top.theillusivec4.curios.api.CuriosTags.createItemTag(GunsmithPendantItem.SOCKET_ID));
        boolean playerSlot = CuriosApi.getEntitySlots(net.minecraft.world.entity.EntityType.PLAYER)
                .containsKey(GunsmithPendantItem.SOCKET_ID);
        source.sendSuccess(() -> Component.literal("recipe gunsmith_pendant=" + present
                + " pendant_assembly=" + assembly + " curiosTag=" + tagged + " playerSlot=" + playerSlot), false);
        return present && assembly ? 1 : 0;
    }
}
