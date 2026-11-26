package dev.xkmc.arcanegunsmith.content;

import dev.xkmc.arcanegunsmith.ArcaneGunsmith;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class AGItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ArcaneGunsmith.MODID);

    public static final Map<PendantTier, DeferredItem<TieredPendantItem>> PENDANTS = new EnumMap<>(PendantTier.class);

    static {
        for (PendantTier tier : PendantTier.values()) {
            PENDANTS.put(tier, ITEMS.registerItem(tier.id(),
                    properties -> new TieredPendantItem(properties, tier),
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
        }
    }

    private AGItems() {
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }

    public static ItemStack stack(PendantTier tier) {
        return new ItemStack(PENDANTS.get(tier).get());
    }

    public static List<Item> pendantItems() {
        List<Item> list = new ArrayList<>();
        for (DeferredItem<TieredPendantItem> item : PENDANTS.values()) {
            list.add(item.get());
        }
        return list;
    }
}
