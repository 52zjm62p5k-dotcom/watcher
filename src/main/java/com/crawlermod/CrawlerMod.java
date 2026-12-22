package com.crawlermod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.GeckoLib;

import java.util.HashMap;
import java.util.Map;

@Mod(CrawlerMod.ID)
public class CrawlerMod {
    public static final String ID = "crawler";

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);

    public static final RegistryObject<EntityType<CrawlerEntity>> CRAWLER = ENTITIES.register("crawler",
            () -> EntityType.Builder.of(CrawlerEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, CrawlerEntity.HEIGHT).clientTrackingRange(10).build("crawler"));
    public static final RegistryObject<Item> EGG = ITEMS.register("crawler_spawn_egg",
            () -> new ForgeSpawnEggItem(CRAWLER, 0x2a1d1f, 0x7a1015, new Item.Properties()));

    // every sound event has several variants listed in sounds.json
    static final String[] SOUND_NAMES = {"breath", "crawl", "wall", "detect", "chase", "growl", "dash", "dash_land",
            "roar", "attack", "swipe", "hit", "search", "lost", "hurt"};
    private static final Map<String, RegistryObject<SoundEvent>> SOUND_MAP = new HashMap<>();

    static {
        for (String name : SOUND_NAMES) {
            SOUND_MAP.put(name, SOUNDS.register(name,
                    () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name))));
        }
    }

    public static SoundEvent sound(String name) {
        return SOUND_MAP.get(name).get();
    }

    public CrawlerMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        GeckoLib.initialize();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(CRAWLER.get(), CrawlerEntity.attributes().build()));
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> SpawnPlacements.register(CRAWLER.get(),
                SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules)));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(EGG);
        });
    }
}
