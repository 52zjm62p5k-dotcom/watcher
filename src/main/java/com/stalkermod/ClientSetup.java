package com.stalkermod;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid = StalkerMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(StalkerMod.STALKER.get(), Renderer::new);
    }

    private static ResourceLocation res(String path) {
        return new ResourceLocation(StalkerMod.ID, path);
    }

    static class Model extends GeoModel<StalkerEntity> {
        @Override
        public ResourceLocation getModelResource(StalkerEntity e) {
            return res("geo/stalker.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(StalkerEntity e) {
            return res("textures/entity/stalker.png");
        }

        @Override
        public ResourceLocation getAnimationResource(StalkerEntity e) {
            return res("animations/stalker.animation.json");
        }
    }

    static class Renderer extends GeoEntityRenderer<StalkerEntity> {
        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx, new Model());
            withScale(0.65F);
        }
    }
}
