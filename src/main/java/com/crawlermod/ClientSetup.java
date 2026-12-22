package com.crawlermod;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid = CrawlerMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(CrawlerMod.CRAWLER.get(), Renderer::new);
    }

    private static ResourceLocation res(String path) {
        return new ResourceLocation(CrawlerMod.ID, path);
    }

    static class Model extends GeoModel<CrawlerEntity> {
        @Override
        public ResourceLocation getModelResource(CrawlerEntity e) {
            return res("geo/crawler.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(CrawlerEntity e) {
            return res("textures/entity/crawler.png");
        }

        @Override
        public ResourceLocation getAnimationResource(CrawlerEntity e) {
            return res("animations/crawler.animation.json");
        }

        // The head follows where the creature is looking, on top of the animation
        @Override
        public void setCustomAnimations(CrawlerEntity animatable, long instanceId, AnimationState<CrawlerEntity> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            var head = getAnimationProcessor().getBone("head");
            var data = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (head != null && data != null && animatable.getStateId() != CrawlerEntity.HANG) {
                head.setRotX(head.getRotX() + data.headPitch() * ((float) Math.PI / 180F) * 0.6F);
                head.setRotY(head.getRotY() + data.netHeadYaw() * ((float) Math.PI / 180F) * 0.8F);
            }
        }
    }

    static class Renderer extends GeoEntityRenderer<CrawlerEntity> {
        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx, new Model());
            withScale(0.7F);
        }
    }
}
