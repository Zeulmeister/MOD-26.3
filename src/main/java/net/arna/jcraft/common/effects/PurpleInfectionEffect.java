package net.arna.jcraft.common.effects;

import net.arna.jcraft.api.AttackData;
import net.arna.jcraft.api.Attacks;
import net.arna.jcraft.api.component.living.CommonHitPropertyComponent;
import net.arna.jcraft.api.registry.JStandTypeRegistry;
import net.arna.jcraft.api.stand.StandType;
import net.arna.jcraft.common.entity.damage.JDamageSources;
import net.arna.jcraft.platform.JComponentPlatformUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public class PurpleInfectionEffect extends MobEffect {
    private static final Map<LivingEntity, LivingEntity> INFECTORS = Collections.synchronizedMap(new WeakHashMap<>());

    public static void trackInfector(LivingEntity victim, @Nullable LivingEntity infector) {
        if (infector != null) {
            INFECTORS.put(victim, infector);
        }
    }

    public static void clearAll() {
        INFECTORS.clear();
    }

    public PurpleInfectionEffect() {
        super(MobEffectCategory.HARMFUL, 0xA34AB5);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(final int duration, final int amplifier) {
        int i = 0b101000 >> amplifier;
        return i <= 0 || duration % i == 0;
    }

    @Override
    public boolean applyEffectTick(final ServerLevel level, final LivingEntity entity, final int amplifier) {
        final StandType standType = JComponentPlatformUtils.getStandComponent(entity).getType();
        float damage = 0.6666f;
        if (standType == JStandTypeRegistry.PURPLE_HAZE_DISTORTION.get()) {
            damage /= 3.0f;
        }
        final LivingEntity infector = INFECTORS.get(entity);
        final DamageSource source = JDamageSources.phpoison(level, infector);
        if (entity.invulnerableTime > 10.0F) {
            return true;
        }
        Attacks.damageLogic(
                level,
                entity,
                new AttackData(
                        Vec3.ZERO, 0, 0, false, damage, false, 0,
                        source, infector, CommonHitPropertyComponent.HitAnimation.MID, null,
                        false, false, false
                )
        );
        return true;
    }
}
