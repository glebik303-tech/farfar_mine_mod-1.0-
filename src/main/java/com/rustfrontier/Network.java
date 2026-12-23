package com.rustfrontier;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class Network {
    public record Reload() {}

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RustFrontier.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    public static void register() {
        CHANNEL.registerMessage(0, Reload.class, (msg, buf) -> {}, buf -> new Reload(), (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null && player.getMainHandItem().getItem() instanceof RevolverItem) {
                    RevolverItem.startReload(player, player.getMainHandItem());
                }
            });
            ctx.get().setPacketHandled(true);
        });
    }
}
