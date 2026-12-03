package net.arna.jcraft.common.attack.moves.shared;

import com.mojang.datafixers.kinds.App;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import lombok.NonNull;
import net.arna.jcraft.api.attack.IAttacker;
import net.arna.jcraft.api.attack.MoveType;
import net.arna.jcraft.api.attack.moves.AbstractBarrageAttack;
import net.arna.jcraft.common.config.JServerConfig;
import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.arna.jcraft.common.gravity.api.GravityChangerAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * A simple attack that performs at a set interval.
 * The user may crouch to break blocks.
 */
public final class MainBarrageAttack<A extends IAttacker<? extends A, ?>> extends AbstractBarrageAttack<MainBarrageAttack<A>, A> {
    private static final int MINING_BARRAGE_TIME = 200;
    @Getter
    private final float mineableHardness;
    private final int baseStun, baseDuration;
    private boolean breakBlocks = false;

    public MainBarrageAttack(final int cooldown, final int windup, final int duration, final float moveDistance, final float damage, final int stun,
                             final float hitboxSize, final float knockback, final float offset, final int interval, final float mineableHardness) {
        super(cooldown, windup, duration, moveDistance, damage, stun, hitboxSize, knockback, offset, interval);
        this.mineableHardness = mineableHardness;
        this.baseDuration = duration;
        this.baseStun = stun;
        withShockwaves();
        withHoldable();
    }

    @Override
    public @NonNull MoveType<MainBarrageAttack<A>> getMoveType() {
        return Type.INSTANCE.cast();
    }

    @Override
    public void onInitiate(final A attacker) {
        final boolean allowMining = JServerConfig.MINING_BARRAGE.getValue()
                || (attacker instanceof OriginEntity && JServerConfig.ORIGIN_SANDBOX_MODE.getValue());
        breakBlocks = attacker.getUserOrThrow().isShiftKeyDown() && allowMining;
        if (!mayBreak(attacker.getUser(), null)) {
            breakBlocks = false;
        }

        withDuration(breakBlocks ? MINING_BARRAGE_TIME : baseDuration);
        super.onInitiate(attacker);
        withStun(breakBlocks ? 1 : baseStun);
    }

    @Override
    public boolean canFinish(final A attacker) {
        if (breakBlocks) {
            return false;
        }
        return super.canFinish(attacker);
    }

    @Override
    protected @NonNull MainBarrageAttack<A> getThis() {
        return this;
    }

    @Override
    protected boolean shouldUseSimpleBlockBreakage() {
        return !breakBlocks;
    }

    @Override
    public @NonNull Set<LivingEntity> perform(final A attacker, final LivingEntity user) {
        final Set<LivingEntity> targets = super.perform(attacker, user);

        if (breakBlocks) {
            final ServerLevel serverWorld = (ServerLevel) user.level();
            final net.minecraft.world.phys.BlockHitResult hit = raycastAimedBlock(serverWorld, attacker, 4.5);
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                final BlockPos center = hit.getBlockPos();
                if (canMine(serverWorld, center, user)) {
                    final var neighbors = visibleImpactNeighbors(serverWorld, attacker, hit);
                    destroyMinedBlock(serverWorld, center, attacker, user);
                    for (final BlockPos neighbor : neighbors) {
                        if (canMine(serverWorld, neighbor, user)) {
                            destroyMinedBlock(serverWorld, neighbor, attacker, user);
                        }
                    }
                }
            }
        }

        if (attacker.getBaseEntity().level() instanceof ServerLevel serverLevel) {
            final Vec3 look = attacker.getBaseEntity().getLookAngle();
            Vec3 right = new Vec3(-look.z, 0.0, look.x);
            if (right.lengthSqr() > 1.0e-4) {
                right = right.normalize();
            } else {
                right = new Vec3(1.0, 0.0, 0.0);
            }
            final double sideSign = (attacker.getBaseEntity().tickCount % 2 == 0) ? 1.0 : -1.0;
            final Vec3 strikePos = attacker.getBaseEntity().position()
                    .add(right.scale(sideSign * 1.25))
                    .add(0.0, 1.45, 0.0);
            serverLevel.sendParticles(
                    net.arna.jcraft.api.registry.JParticleTypeRegistry.DO.get(),
                    strikePos.x, strikePos.y, strikePos.z,
                    1, 0.2, 0.25, 0.2, 0.02
            );
        }

        return targets;
    }

    private void destroyMinedBlock(final ServerLevel world, final BlockPos pos, final A attacker, final LivingEntity user) {
        if (!(attacker instanceof OriginEntity) || !(user instanceof ServerPlayer sp)) {
            world.destroyBlock(pos, true, user);
            return;
        }
        final BlockState state = world.getBlockState(pos);
        final BlockEntity blockEntity = world.getBlockEntity(pos);
        final ItemStack mainHand = sp.getMainHandItem();
        final ItemStack offHand = sp.getOffhandItem();
        final ItemStack toolForLoot;
        if (mainHand.has(DataComponents.TOOL)) {
            toolForLoot = mainHand.copy();
        } else if (offHand.has(DataComponents.TOOL)) {
            toolForLoot = offHand.copy();
        } else {
            toolForLoot = new ItemStack(Items.NETHERITE_PICKAXE);
        }
        final List<ItemStack> drops = Block.getDrops(state, world, pos, blockEntity, sp, toolForLoot);
        if (!world.destroyBlock(pos, false, sp)) {
            return;
        }
        for (final ItemStack drop : drops) {
            if (drop.isEmpty()) {
                continue;
            }
            if (!sp.getInventory().add(drop) && !drop.isEmpty()) {
                Containers.dropItemStack(world, sp.getX(), sp.getY() + 0.5, sp.getZ(), drop);
            }
        }
        state.spawnAfterBreak(world, sp.blockPosition(), toolForLoot, true);
    }

    private boolean canMine(final ServerLevel world, final BlockPos pos, final LivingEntity user) {
        return mayBreak(user, pos, state -> state.getDestroySpeed(world, pos) >= 0
                && state.getBlock().defaultDestroyTime() <= mineableHardness);
    }

    @Override
    public @NonNull MainBarrageAttack<A> copy() {
        return copyExtras(new MainBarrageAttack<>(getCooldown(), getWindup(), baseDuration, getMoveDistance(), getDamage(), baseStun,
                getHitboxSize(), getKnockback(), getOffset(), getInterval(), mineableHardness));
    }

    public static class Type extends AbstractBarrageAttack.Type<MainBarrageAttack<?>> {
        public static final Type INSTANCE = new Type();

        @Override
        protected @NonNull App<RecordCodecBuilder.Mu<MainBarrageAttack<?>>, MainBarrageAttack<?>> buildCodec(RecordCodecBuilder.Instance<MainBarrageAttack<?>> instance) {
            return instance.group(extras(), attackExtras(), cooldown(), windup(), duration(), moveDistance(), damage(),
                    stun(), hitboxSize(), knockback(), offset(), interval(),
                    Codec.FLOAT.fieldOf("mineable_hardness").forGetter(MainBarrageAttack::getMineableHardness))
                    .apply(instance, applyAttackExtras(MainBarrageAttack::new));
        }
    }
}
