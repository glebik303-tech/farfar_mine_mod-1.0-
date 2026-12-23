package com.rustfrontier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class RevolverItem extends Item {
    private static final int CHAMBERS = 6;
    private static final int RELOAD_TICKS = 40;
    private static final double RANGE = 40.0;
    private static final float DAMAGE = 8.0F;

    public RevolverItem(Properties properties) {
        super(properties);
    }

    private static int ammo(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        return tag.contains("Ammo") ? tag.getInt("Ammo") : CHAMBERS;
    }

    private static int reloadLeft(ItemStack stack) {
        return stack.getOrCreateTag().getInt("Reload");
    }

    public static void startReload(Player player, ItemStack stack) {
        if (reloadLeft(stack) > 0 || ammo(stack) == CHAMBERS) return;
        stack.getOrCreateTag().putInt("Reload", RELOAD_TICKS);
        sound(player, SoundEvents.IRON_TRAPDOOR_OPEN, 1.6F);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || reloadLeft(stack) > 0) {
            return InteractionResultHolder.fail(stack);
        }
        int ammo = ammo(stack);
        if (ammo <= 0) {
            if (!level.isClientSide) startReload(player, stack);
            return InteractionResultHolder.consume(stack);
        }
        player.getCooldowns().addCooldown(this, 8);
        if (level.isClientSide) {
            player.setXRot(player.getXRot() - 3.0F); // отдача
        } else {
            stack.getOrCreateTag().putInt("Ammo", ammo - 1);
            shoot((ServerLevel) level, player);
            player.displayClientMessage(Component.literal((ammo - 1) + " / " + CHAMBERS), true);
        }
        return InteractionResultHolder.consume(stack);
    }

    private void shoot(ServerLevel level, Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = start.add(look.scale(RANGE));
        HitResult wall = level.clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();

        AABB area = player.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, start, end, area,
                e -> e instanceof LivingEntity && e.isAlive() && e != player);
        if (hit != null) {
            end = hit.getLocation();
            hit.getEntity().hurt(level.damageSources().playerAttack(player), DAMAGE);
        }
        for (int i = 2; i < (int) start.distanceTo(end); i += 2) {
            Vec3 p = start.add(look.scale(i));
            level.sendParticles(ParticleTypes.SMOKE, p.x, p.y - 0.1, p.z, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 8, 0.1, 0.1, 0.1, 0.1);
        sound(player, SoundEvents.FIREWORK_ROCKET_BLAST, 0.8F);
    }

    private static void sound(Player player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, pitch);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof Player player) || reloadLeft(stack) <= 0) return;
        if (!selected) { // убрали из рук — перезарядка сорвана
            stack.getOrCreateTag().remove("Reload");
            return;
        }
        int left = reloadLeft(stack) - 1;
        stack.getOrCreateTag().putInt("Reload", left);
        if (left == 0) {
            stack.getOrCreateTag().putInt("Ammo", CHAMBERS);
            sound(player, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.6F);
            player.displayClientMessage(Component.literal(CHAMBERS + " / " + CHAMBERS), true);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack stack, float partialTick, float equip, float swing) {
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                pose.translate(side * 0.56F, -0.52F - equip * 0.6F, -0.72F);
                int left = stack.hasTag() ? stack.getTag().getInt("Reload") : 0;
                if (left > 0) { // опускаем ствол и прокручиваем барабан
                    float progress = 1.0F - Math.max(0F, left - partialTick) / RELOAD_TICKS;
                    float dip = (float) Math.sin(progress * Math.PI);
                    pose.translate(0F, -0.15F * dip, 0F);
                    pose.mulPose(Axis.XP.rotationDegrees(-35F * dip));
                    pose.mulPose(Axis.ZP.rotationDegrees(side * 720F * progress));
                }
                return true;
            }
        });
    }
}
