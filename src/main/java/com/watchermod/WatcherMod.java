package com.watchermod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.GeckoLib;

@Mod(WatcherMod.ID)
public class WatcherMod {
    public static final String ID = "watcher";

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);

    public static final RegistryObject<EntityType<WatcherEntity>> WATCHER = ENTITIES.register("watcher",
            () -> EntityType.Builder.of(WatcherEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 3.8F).clientTrackingRange(10).build("watcher"));
    public static final RegistryObject<Item> EGG = ITEMS.register("watcher_spawn_egg",
            () -> new ForgeSpawnEggItem(WATCHER, 0x6b5f50, 0x3a0a08, new Item.Properties()));

    public static final RegistryObject<SoundEvent> STEP = sound("step");
    public static final RegistryObject<SoundEvent> CREAK = sound("creak");
    public static final RegistryObject<SoundEvent> BREATH = sound("breath");
    public static final RegistryObject<SoundEvent> WATCH = sound("watch");
    public static final RegistryObject<SoundEvent> ATTACK = sound("attack");
    public static final RegistryObject<SoundEvent> VANISH = sound("vanish");

    public static final RegistryObject<SoundEvent> RATTLE = sound("rattle");

    public static final RegistryObject<SoundEvent> CHATTER = sound("chatter");

    public static final ForgeConfigSpec CONFIG;
    public static final ForgeConfigSpec.DoubleValue HEALTH, DAMAGE, SPAWN_CHANCE;
    public static final ForgeConfigSpec.IntValue SPAWN_INTERVAL, STALK_SECONDS, AGGRO_RANGE;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        HEALTH = b.defineInRange("health", 80.0, 1.0, 1024.0);
        DAMAGE = b.defineInRange("damage", 8.0, 0.0, 1000.0);
        SPAWN_CHANCE = b.comment("Chance to appear at night per check").defineInRange("spawnChance", 0.15, 0.0, 1.0);
        SPAWN_INTERVAL = b.comment("Ticks between checks").defineInRange("spawnInterval", 1200, 100, 72000);
        STALK_SECONDS = b.comment("Unseen stalking time before it attacks").defineInRange("stalkSeconds", 60, 5, 3600);
        AGGRO_RANGE = b.comment("Distance at which it starts hunting").defineInRange("aggroRange", 20, 4, 64);
        CONFIG = b.build();
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name)));
    }

    public WatcherMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        GeckoLib.initialize();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(WATCHER.get(), WatcherEntity.attributes().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(EGG);
        });
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CONFIG);
        MinecraftForge.EVENT_BUS.register(new NightSpawner());
    }
}
