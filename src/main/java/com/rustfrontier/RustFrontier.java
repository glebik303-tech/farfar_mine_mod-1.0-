package com.rustfrontier;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(RustFrontier.ID)
public class RustFrontier {
    public static final String ID = "rustfrontier";

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final RegistryObject<Block> BOARD = BLOCKS.register("contract_board",
            () -> new ContractBoardBlock(BlockBehaviour.Properties.of().strength(2.0F)));
    public static final RegistryObject<Item> BOARD_ITEM = ITEMS.register("contract_board",
            () -> new BlockItem(BOARD.get(), new Item.Properties()));

    public static final RegistryObject<EntityType<DustDead>> DUST_DEAD = ENTITIES.register("dust_dead",
            () -> EntityType.Builder.of(DustDead::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).build("dust_dead"));

    public static final RegistryObject<Item> REVOLVER = ITEMS.register("revolver",
            () -> new RevolverItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> DUST_DEAD_EGG = ITEMS.register("dust_dead_spawn_egg",
            () -> new ForgeSpawnEggItem(DUST_DEAD, 0x9C7A4F, 0x3B2A1E, new Item.Properties()));

    public RustFrontier() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::creativeTab);
        Network.register();
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(DUST_DEAD.get(), DustDead.createAttributes().build());
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(REVOLVER);
            event.accept(BOARD_ITEM);
            event.accept(DUST_DEAD_EGG);
        }
    }
}
