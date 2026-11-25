package dev.xkmc.arcanegunsmith.content;

import dev.xkmc.arcanegunsmith.ArcaneGunsmith;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AGItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ArcaneGunsmith.MODID);

    public static final DeferredItem<GunsmithPendantItem> GUNSMITH_PENDANT = ITEMS.registerItem(
            "gunsmith_pendant",
            GunsmithPendantItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
    );

    private AGItems() {
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
