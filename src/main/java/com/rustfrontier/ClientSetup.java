package com.rustfrontier;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public class ClientSetup {
    static final KeyMapping RELOAD = new KeyMapping("key.rustfrontier.reload",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.gameplay");

    @Mod.EventBusSubscriber(modid = RustFrontier.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(RELOAD);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(RustFrontier.DUST_DEAD.get(), DustDeadRenderer::new);
        }
    }

    @Mod.EventBusSubscriber(modid = RustFrontier.ID, value = Dist.CLIENT)
    public static class ForgeBus {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            while (RELOAD.consumeClick()) {
                Network.CHANNEL.sendToServer(new Network.Reload());
            }
        }
    }

    static class DustDeadRenderer extends HumanoidMobRenderer<DustDead, HumanoidModel<DustDead>> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation(RustFrontier.ID, "textures/entity/dust_dead.png");

        DustDeadRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(DustDead entity) {
            return TEXTURE;
        }
    }
}
