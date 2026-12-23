package com.rustfrontier;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

@Mod.EventBusSubscriber(modid = RustFrontier.ID)
public class Mission {
    private static final int GOAL = 12;
    private static final int MAX_ALIVE = 5;
    private static final int HOLD_TICKS = 20 * 20;

    private static final Set<UUID> squad = new HashSet<>();
    private static final Set<UUID> mobs = new HashSet<>();
    private static BlockPos home, camp;
    private static ServerBossEvent bar;
    private static int kills, hold, ticks;

    public static void start(ServerPlayer leader, BlockPos board) {
        ServerLevel level = leader.serverLevel();
        if (bar != null) {
            leader.sendSystemMessage(Component.literal("Отряд уже на задании."));
            return;
        }
        if (level.dimension() != Level.OVERWORLD) {
            leader.sendSystemMessage(Component.literal("Контракты берут только в обычном мире."));
            return;
        }
        home = board;
        kills = hold = ticks = 0;
        int x = board.getX() + 500, z = board.getZ();
        level.getChunk(x >> 4, z >> 4);
        camp = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        bar = new ServerBossEvent(Component.literal("Контракт"),
                BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isSpectator() && p.blockPosition().closerThan(board, 10) && squad.size() < 4) {
                squad.add(p.getUUID());
                bar.addPlayer(p);
                p.teleportTo(level, x + 0.5, camp.getY() + 1, z + 0.5, p.getYRot(), 0);
                if (!p.getInventory().contains(new ItemStack(RustFrontier.REVOLVER.get()))) {
                    p.getInventory().add(new ItemStack(RustFrontier.REVOLVER.get()));
                }
            }
        }
        if (squad.isEmpty()) end(level.getServer(), false);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || bar == null) return;
        ServerLevel level = event.getServer().overworld();
        List<ServerPlayer> alive = new ArrayList<>();
        for (Iterator<UUID> it = squad.iterator(); it.hasNext(); ) {
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(it.next());
            if (p == null || !p.isAlive() || p.level() != level) {
                it.remove();
                if (p != null) bar.removePlayer(p);
            } else alive.add(p);
        }
        if (alive.isEmpty()) {
            end(event.getServer(), false);
            return;
        }
        ticks++;
        mobs.removeIf(id -> {
            Entity e = level.getEntity(id);
            return ticks % 100 == 0 && (e == null || e.isRemoved());
        });
        if (ticks % 40 == 0 && mobs.size() < MAX_ALIVE) spawn(level, alive);

        if (kills < GOAL) {
            bar.setName(Component.literal("Упокой мертвецов: " + kills + " / " + GOAL));
            bar.setProgress((float) kills / GOAL);
            return;
        }
        if (ticks % 5 == 0) {
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, camp.getX() + 0.5 + Math.cos(a) * 5,
                        camp.getY() + 0.5, camp.getZ() + 0.5 + Math.sin(a) * 5, 1, 0, 0, 0, 0);
            }
        }
        boolean together = alive.stream().allMatch(p ->
                p.distanceToSqr(camp.getX() + 0.5, p.getY(), camp.getZ() + 0.5) <= 25);
        if (together) hold++;
        bar.setName(Component.literal(together ? "Дрезина подходит, держитесь!" : "Вернитесь в зелёный круг"));
        bar.setProgress((float) hold / HOLD_TICKS);
        if (hold >= HOLD_TICKS) end(event.getServer(), true);
    }

    private static void spawn(ServerLevel level, List<ServerPlayer> alive) {
        ServerPlayer target = alive.get(level.random.nextInt(alive.size()));
        double a = level.random.nextDouble() * Math.PI * 2;
        int x = target.getBlockX() + (int) (Math.cos(a) * 14);
        int z = target.getBlockZ() + (int) (Math.sin(a) * 14);
        level.getChunk(x >> 4, z >> 4);
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        DustDead mob = RustFrontier.DUST_DEAD.get().spawn(level, pos, MobSpawnType.EVENT);
        if (mob != null) {
            mob.setPersistenceRequired();
            mob.setTarget(target);
            mobs.add(mob.getUUID());
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x + 0.5, pos.getY() + 1, z + 0.5, 20, 0.3, 0.8, 0.3, 0);
        }
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide && mobs.remove(event.getEntity().getUUID())) kills++;
    }

    private static void end(MinecraftServer server, boolean won) {
        ServerLevel level = server.overworld();
        for (UUID id : mobs) {
            Entity e = level.getEntity(id);
            if (e != null) e.discard();
        }
        for (UUID id : squad) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !won) continue;
            p.teleportTo(level, home.getX() + 0.5, home.getY(), home.getZ() + 1.5, 180, 0);
            p.getInventory().add(new ItemStack(Items.GOLD_INGOT, 8));
            p.sendSystemMessage(Component.literal("Контракт выполнен! Награда: 8 золотых слитков."));
        }
        if (!won) server.getPlayerList().broadcastSystemMessage(Component.literal("Контракт провален."), false);
        bar.removeAllPlayers();
        bar = null;
        squad.clear();
        mobs.clear();
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (bar != null) end(event.getServer(), false);
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("frontier").requires(s -> s.hasPermission(2))
                .then(Commands.literal("lobby").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    buildDepot(p.serverLevel(), p.blockPosition());
                    return 1;
                })));
    }

    private static void buildDepot(ServerLevel level, BlockPos c) {
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                level.setBlockAndUpdate(c.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
                for (int y = 0; y <= 4; y++) level.setBlockAndUpdate(c.offset(x, y, z), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(c.offset(x, 5, z), Blocks.DARK_OAK_SLAB.defaultBlockState());
            }
        }
        for (int x : new int[]{-6, 6}) {
            for (int z : new int[]{-6, 6}) {
                for (int y = 0; y <= 4; y++) level.setBlockAndUpdate(c.offset(x, y, z), Blocks.STRIPPED_OAK_LOG.defaultBlockState());
                level.setBlockAndUpdate(c.offset(x - Integer.signum(x), 0, z - Integer.signum(z)), Blocks.LANTERN.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(c.offset(0, 1, -5), RustFrontier.BOARD.get().defaultBlockState());
        level.setBlockAndUpdate(c.offset(0, 0, -5), Blocks.BARREL.defaultBlockState());
        for (int z = -6; z <= 6; z++) level.setBlockAndUpdate(c.offset(4, 0, z), Blocks.RAIL.defaultBlockState());
    }
}
