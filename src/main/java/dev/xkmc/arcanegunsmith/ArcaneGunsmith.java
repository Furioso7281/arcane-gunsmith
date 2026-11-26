package dev.xkmc.arcanegunsmith;

import com.mojang.logging.LogUtils;
import dev.xkmc.arcanegunsmith.client.PendantColors;
import dev.xkmc.arcanegunsmith.content.AGConfig;
import dev.xkmc.arcanegunsmith.content.AGItems;

import dev.xkmc.arcanegunsmith.content.PendantCasting;
import dev.xkmc.arcanegunsmith.content.PendantCommands;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

/**
 * 奥法枪匠 / Arcane Gunsmith.
 *
 * <p>TaCZ x Thaumaturge bridge: a Curios pendant that sockets an inscribed wand focus and, on every
 * gun shot, spends the pendant's own vis to release that focus's spell.
 */
@Mod(ArcaneGunsmith.MODID)
public class ArcaneGunsmith {
    public static final String MODID = "arcane_gunsmith";
    public static final Logger LOG = LogUtils.getLogger();

    public ArcaneGunsmith(IEventBus modBus, ModContainer container) {
        AGItems.register(modBus);

        AGConfig.init(container);
        modBus.addListener(ArcaneGunsmith::onCreativeTab);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modBus.addListener(PendantColors::register);
        }
        NeoForge.EVENT_BUS.addListener(PendantCasting::onGunFirePost);
        NeoForge.EVENT_BUS.addListener(PendantCommands::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public static boolean debug() {
        return Boolean.getBoolean("arcane_gunsmith.debug") || "true".equalsIgnoreCase(System.getenv("ARCANE_GUNSMITH_DEBUG"));
    }

    private static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        boolean thaumaturgeTab = "thaumaturge".equals(event.getTabKey().location().getNamespace());
        if (thaumaturgeTab || event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            for (Item item : AGItems.pendantItems()) {
                event.accept(new ItemStack(item));
            }
        }
    }
}
