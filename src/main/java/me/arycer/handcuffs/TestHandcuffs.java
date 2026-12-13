package me.arycer.handcuffs;

import me.arycer.handcuffs.item.CuffTool;
import me.arycer.handcuffs.item.HandcuffsItem;
import me.arycer.handcuffs.network.CuffNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.core.registries.Registries;
import software.bernie.geckolib.GeckoLib;

@Mod(TestHandcuffs.ID)
public final class TestHandcuffs {
    public static final String ID = "testhandcuffs";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<Item> HANDCUFFS = ITEMS.register("handcuffs", HandcuffsItem::new);
    public static final RegistryObject<Item> KEY = ITEMS.register("handcuff_key", CuffTool::new);
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("items", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.testhandcuffs"))
            .icon(() -> HANDCUFFS.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(HANDCUFFS.get());
                output.accept(KEY.get());
            }).build());

    public TestHandcuffs(FMLJavaModLoadingContext context) {
        GeckoLib.initialize();
        IEventBus bus = context.getModEventBus();
        ITEMS.register(bus);
        TABS.register(bus);
        CuffNetwork.register();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
