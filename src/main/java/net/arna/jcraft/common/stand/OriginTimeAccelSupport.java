package net.arna.jcraft.common.stand;

import net.arna.jcraft.api.registry.JParticleTypeRegistry;
import net.arna.jcraft.api.registry.JStatusRegistry;
import net.arna.jcraft.common.config.JServerConfig;
import net.arna.jcraft.common.entity.stand.MadeInHeavenEntity;
import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.arna.jcraft.common.util.JUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Common Time Acceleration runtime helper for {@link OriginEntity}, bringing Speed/Haste scaling,
 * sprint auto-step, water walking, and smooth client entity ticking when Time Acceleration is equipped.
 */
public final class OriginTimeAccelSupport {
    private static final float AUTOSTEP_HEIGHT = 1.0f;
    private static final float DEFAULT_STEP_HEIGHT = 0.6f;

    private OriginTimeAccelSupport() {}

    public static boolean tick(final OriginEntity origin, final LivingEntity user, final boolean wasStepBoosted) {
        final int aTime = origin.getAccelTime();
        if (aTime <= 0) {
            if (wasStepBoosted) {
                JUtils.setMaxUpStep(user, DEFAULT_STEP_HEIGHT);
            }
            return false;
        }

        boolean nextStepBoosted = wasStepBoosted;
        if (user.isSprinting()) {
            JUtils.setMaxUpStep(user, AUTOSTEP_HEIGHT);
            nextStepBoosted = true;
            user.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 2, 6, true, false));
            user.addEffect(new MobEffectInstance(
                    BuiltInRegistries.MOB_EFFECT.wrapAsHolder(JStatusRegistry.WATER_WALKING.get()), 2, 0, true, false));
        } else if (wasStepBoosted) {
            JUtils.setMaxUpStep(user, DEFAULT_STEP_HEIGHT);
            nextStepBoosted = false;
        }

        if (origin.level().isClientSide()) {
            if (aTime > 1) {
                spawnSpeedParticles(origin.getRandom(), origin);
                if (JServerConfig.MIH_ACCELERATE_TICKS.getValue()) {
                    final List<Entity> toCatch = origin.level().getEntitiesOfClass(
                            Entity.class, origin.getBoundingBox().inflate(96), EntitySelector.NO_CREATIVE_OR_SPECTATOR);
                    for (Entity entity : toCatch) {
                        if (entity instanceof LivingEntity) {
                            continue;
                        }
                        if (entity.position().distanceToSqr(new Vec3(entity.xo, entity.yo, entity.zo)) > 0) {
                            spawnSpeedParticles(origin.getRandom(), entity);
                        }
                        entity.tick();
                    }
                }
            }
            return nextStepBoosted;
        }

        int speed = origin.getSpeedometer();
        if (origin.tickCount % 5 == 0 && speed < MadeInHeavenEntity.MAXIMUM_SPEEDOMETER) {
            speed++;
            origin.setSpeedometer(speed);
        }
        if (!user.hasEffect(JStatusRegistry.DAZED.asHolder())) {
            final int amplifier = Math.max(1, speed / 3);
            user.addEffect(new MobEffectInstance(MobEffects.SPEED, 20, amplifier, true, false));
            user.addEffect(new MobEffectInstance(MobEffects.HASTE, 20, amplifier, true, false));
        }
        return nextStepBoosted;
    }

    public static void cleanup(final LivingEntity user, final boolean wasStepBoosted) {
        if (user != null && wasStepBoosted) {
            JUtils.setMaxUpStep(user, DEFAULT_STEP_HEIGHT);
        }
    }

    private static void spawnSpeedParticles(final RandomSource random, final Entity entity) {
        final AABB box = entity.getBoundingBox();
        for (int i = 0; i < box.getSize(); i++) {
            entity.level().addParticle(JParticleTypeRegistry.SPEED_PARTICLE.get(),
                    random.nextDouble() * box.getXsize() + box.minX,
                    random.nextDouble() * box.getYsize() + box.minY,
                    random.nextDouble() * box.getZsize() + box.minZ,
                    0, 0, 0);
        }
    }
}
