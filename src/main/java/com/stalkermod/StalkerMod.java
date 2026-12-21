package com.stalkermod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.GeckoLib;

@Mod(StalkerMod.ID)
public class StalkerMod {
    public static final String ID = "stalker";

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);

    public static final RegistryObject<EntityType<StalkerEntity>> STALKER = ENTITIES.register("stalker",
            () -> EntityType.Builder.of(StalkerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 3.1F).clientTrackingRange(10).build("stalker"));
    public static final RegistryObject<Block> TRAP = BLOCKS.register("trap",
            () -> new TrapBlock(BlockBehaviour.Properties.of().strength(0.5F).noCollission().noOcclusion()));
    public static final RegistryObject<Item> TRAP_ITEM = ITEMS.register("trap",
            () -> new BlockItem(TRAP.get(), new Item.Properties()));
    public static final RegistryObject<Item> EGG = ITEMS.register("stalker_spawn_egg",
            () -> new ForgeSpawnEggItem(STALKER, 0xb29d7e, 0x3e2319, new Item.Properties()));

    public static final RegistryObject<SoundEvent> STEP = sound("step");
    public static final RegistryObject<SoundEvent> BREATH = sound("breath");
    public static final RegistryObject<SoundEvent> CHOP = sound("chop");
    public static final RegistryObject<SoundEvent> SNAP = sound("trap");

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name)));
    }

    public StalkerMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        GeckoLib.initialize();
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(STALKER.get(), StalkerEntity.attributes().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                e.accept(EGG);
                e.accept(TRAP_ITEM);
            }
        });
        MinecraftForge.EVENT_BUS.register(new NightSpawner());
    }
}
