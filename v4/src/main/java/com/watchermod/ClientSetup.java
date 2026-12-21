package com.watchermod;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Pose;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

@Mod.EventBusSubscriber(modid = WatcherMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(WatcherMod.WATCHER.get(), Renderer::new);
    }

    private static String name(WatcherEntity e) {
        return e.getPose() == Pose.SWIMMING ? "watcher_crawl" : e.getPose() == Pose.CROUCHING ? "watcher_wide" : "watcher";
    }

    private static ResourceLocation res(String path) {
        return new ResourceLocation(WatcherMod.ID, path);
    }

    static class Model extends GeoModel<WatcherEntity> {
        @Override
        public ResourceLocation getModelResource(WatcherEntity e) {
            return res("geo/" + name(e) + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(WatcherEntity e) {
            return res("textures/entity/" + name(e) + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(WatcherEntity e) {
            return res("animations/watcher.animation.json");
        }
    }

    static class Renderer extends GeoEntityRenderer<WatcherEntity> {
        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx, new Model());
            addRenderLayer(new GeoRenderLayer<WatcherEntity>(this) {
                @Override
                public void render(PoseStack pose, WatcherEntity e, BakedGeoModel model, RenderType type,
                                   MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
                                   int light, int overlay) {
                    RenderType eyes = RenderType.eyes(res("textures/entity/" + name(e) + "_eyes.png"));
                    getRenderer().reRender(model, pose, buffers, e, eyes, buffers.getBuffer(eyes), partialTick,
                            15728880, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
                }
            });
        }
    }
}
