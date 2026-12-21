package com.watchermod;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid = WatcherMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(WatcherMod.WATCHER.get(), Renderer::new);
    }

    static class Renderer extends GeoEntityRenderer<WatcherEntity> {
        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(new ResourceLocation(WatcherMod.ID, "watcher")));
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }
}
