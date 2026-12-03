package net.arna.jcraft.common.attack.moves.kingcrimson;

import com.mojang.datafixers.kinds.App;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import lombok.NonNull;
import net.arna.jcraft.JCraft;
import net.arna.jcraft.api.attack.MoveType;
import net.arna.jcraft.api.attack.moves.AbstractMove;
import net.arna.jcraft.api.component.living.CommonCooldownsComponent;
import net.arna.jcraft.api.component.living.CommonStandComponent;
import net.arna.jcraft.api.registry.JSoundRegistry;
import net.arna.jcraft.api.registry.JStatusRegistry;
import net.arna.jcraft.api.stand.ITimeEraseCapable;
import net.arna.jcraft.api.stand.StandEntity;
import net.arna.jcraft.common.ai.AttackerBrainInfo;
import net.arna.jcraft.common.attack.moves.shared.TossChargeMove;
import net.arna.jcraft.common.attack.moves.shared.TossMove;
import net.arna.jcraft.common.entity.PlayerCloneEntity;
import net.arna.jcraft.common.network.s2c.ShaderActivationPacket;
import net.arna.jcraft.common.network.s2c.ShaderDeactivationPacket;
import net.arna.jcraft.common.tickable.JEnemies;
import net.arna.jcraft.common.util.CooldownType;
import net.arna.jcraft.common.util.JUtils;
import net.arna.jcraft.platform.JComponentPlatformUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

import java.lang.ref.WeakReference;
import java.util.Set;

@Getter
public final class TimeEraseMove<A extends StandEntity<? extends A, ?>> extends AbstractMove<TimeEraseMove<A>, A> {
    private WeakReference<Mob> doppelganger;
    private final int erasureDuration;

    public TimeEraseMove(final int cooldown, final int windup, final int duration, final float moveDistance, final int erasureDuration) {
        super(cooldown, windup, duration, moveDistance);
        this.erasureDuration = erasureDuration;
    }

    @Override
    public @NonNull MoveType<TimeEraseMove<A>> getMoveType() {
        return Type.INSTANCE.cast();
    }

    @Override
    public void onInitiate(final A attacker) {
        super.onInitiate(attacker);

        if (attacker.getUser() instanceof final ServerPlayer player) {
            player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(JSoundRegistry.TIME_ERASE.get()), SoundSource.PLAYERS,
                    attacker.getX(), attacker.getY(), attacker.getZ(), 1, 1, 0));
        }
    }

    @Override
    public void tick(final A attacker) {
        if (!attacker.hasUser()) return;
        tickTimeErase(attacker);
    }

    @Override
    public @NonNull Set<LivingEntity> perform(final A attacker, final LivingEntity user) {
        int duration = net.arna.jcraft.common.config.JServerConfig.KC_TIME_ERASURE_DURATION.getValue();
        if (attacker instanceof ITimeEraseCapable te) {
            te.setTETime(duration);
        }

        attacker.setCurrentMove(null);
        Mob doppelganger = null;

        if (user instanceof final ServerPlayer player) {
            // Shader handling
            ShaderActivationPacket.send(player, attacker, 0, duration, ShaderActivationPacket.Type.CRIMSON);

            PlayerCloneEntity clone = new PlayerCloneEntity(attacker.level());
            clone.setShouldRenderForMaster(false);
            clone.disableDrops();
            clone.disableItemExchange();
            clone.setKind(PlayerCloneEntity.CloneKind.KING_CRIMSON);

            // Copy properties
            clone.setMaster(player);

            doppelganger = clone;
        } else if (user instanceof Mob mob) {
            doppelganger = JUtils.mobCloneOf(mob);
        }

        this.doppelganger = new WeakReference<>(doppelganger);
        if (doppelganger == null) {
            return Set.of();
        }

        // Copy rotation
        doppelganger.copyPosition(user);
        doppelganger.setYHeadRot(user.getYHeadRot());
        doppelganger.setYBodyRot(user.getVisualRotationYInDegrees());

        // Copy equipment
        doppelganger.setItemSlot(EquipmentSlot.MAINHAND, user.getMainHandItem().copy());
        doppelganger.setItemSlot(EquipmentSlot.OFFHAND, user.getOffhandItem().copy());
        doppelganger.setItemSlot(EquipmentSlot.HEAD, user.getItemBySlot(EquipmentSlot.HEAD).copy());
        doppelganger.setItemSlot(EquipmentSlot.CHEST, user.getItemBySlot(EquipmentSlot.CHEST).copy());
        doppelganger.setItemSlot(EquipmentSlot.LEGS, user.getItemBySlot(EquipmentSlot.LEGS).copy());
        doppelganger.setItemSlot(EquipmentSlot.FEET, user.getItemBySlot(EquipmentSlot.FEET).copy());

        // Copy health and make immortal
        doppelganger.setHealth(user.getHealth());
        doppelganger.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 32767, 9, true, false));

        // Set and summon King Crimson replica, make it block forever
        summonFakeKC(attacker);

        // Look at enemy
        doppelganger.setTarget(user.getLastHurtByMob());

        JEnemies.add(doppelganger, new AttackerBrainInfo(0));

        attacker.level().addFreshEntity(doppelganger);

        return Set.of();
    }

    private void summonFakeKC(final StandEntity<?, ?> attacker) {
        Mob doppelganger = this.doppelganger == null ? null : this.doppelganger.get();
        CommonStandComponent standData = JComponentPlatformUtils.getStandComponent(doppelganger);
        standData.setTypeAndSkin(attacker.getStandType(), attacker.getSkin(), false);
        int originGlowRgb = 0xD85CFF;
        if (attacker.hasUser() && attacker.getUser() != null) {
            originGlowRgb = JComponentPlatformUtils.getStandComponent(attacker.getUser()).getOriginGlowRgb();
            standData.setOriginGlowRgb(originGlowRgb);
        }

        StandEntity<?, ?> clone = JCraft.summon(attacker.level(), doppelganger);
        if (clone == null) {
            return;
        }
        if (clone instanceof net.arna.jcraft.common.entity.stand.OriginEntity originClone) {
            originClone.setCustomGlowRgb(originGlowRgb);
        }

        clone.blocking = true;
        clone.setMoveStun(32767);
        clone.setSilent(true);
    }

    public void tickTimeErase(final StandEntity<?, ?> attacker) {
        if (!(attacker instanceof ITimeEraseCapable te)) {
            return;
        }
        LivingEntity user = attacker.getUserOrThrow();
        int teTime = te.getTETime();
        if (teTime > 0) {
            te.setTETime(--teTime);

            if (attacker.blocking || (
                    (attacker.getCurrentMove() != null && !(attacker.getCurrentMove() instanceof TossChargeMove<?>) && !(attacker.getCurrentMove() instanceof TossMove<?>))
                            && attacker.getMoveStun() < attacker.getCurrentMove().getWindupPoint() * 3 / 2)) {
                cancelTE(attacker);
            }

            // Invulnerability and invisibility
            user.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 10, 9, true, false));
            user.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 10, 0, true, false));
            // Inability to be stunned
            user.removeEffect(JStatusRegistry.DAZED.asHolder());
            // Inability to be hit (by projectiles)
            AABB noBox = new AABB(0, 0, 0, 0, 0, 0);
            user.setBoundingBox(noBox);
            user.noPhysics = true;

            if (teTime <= 0) {
                user.noPhysics = user.isSpectator();
                user.refreshDimensions();
                // Play exit noise
                if (user instanceof ServerPlayer player) {
                    player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(JSoundRegistry.TIME_ERASE_EXIT.get()),
                            SoundSource.PLAYERS, attacker.getX(), attacker.getY(), attacker.getZ(), 1, 1, 0));
                }

                /* Return targets to position
                for (TimeEraseData timeEraseData : timeEraseInfo) {
                    Vec3d tePos = timeEraseData.getPosition();
                    timeEraseData.getEntity().teleport(tePos.x, tePos.y, tePos.z);
                }
                 */
            }
        }

        Mob doppelganger = this.doppelganger == null ? null : this.doppelganger.get();
        if (teTime <= 0 && doppelganger != null) // Doppelgänger disappears at the end of Time Erase
        {
            doppelganger.discard();
        }

        attacker.setSilent(teTime > 0);

        if (user.hasCustomName()) {
            user.setCustomNameVisible(teTime <= 0);
        }
    }

    public void cancelTE(final StandEntity<?, ?> attacker) {
        if (!(attacker instanceof ITimeEraseCapable te)) {
            return;
        }
        final LivingEntity user = attacker.getUserOrThrow();
        final CommonCooldownsComponent cooldowns = JComponentPlatformUtils.getCooldowns(user);
        CooldownType activeCooldownType = CooldownType.STAND_ULTIMATE;
        for (var entry : attacker.getMoveMap().getEntries().values()) {
            if (entry.getMove().getOriginalMove() == this.getOriginalMove() && entry.getCooldownType() != null) {
                activeCooldownType = entry.getCooldownType();
                break;
            }
        }
        cooldowns.setCooldown(activeCooldownType, cooldowns.getCooldown(activeCooldownType) - te.getTETime() * 2);

        te.setTETime(0);
        user.noPhysics = user.isSpectator();
        user.refreshDimensions();
        Mob doppelganger = this.doppelganger == null ? null : this.doppelganger.get();
        if (doppelganger != null) {
            doppelganger.discard();
        }

        if (user instanceof ServerPlayer serverPlayer) {
            ShaderDeactivationPacket.send(serverPlayer, ShaderActivationPacket.Type.CRIMSON);
            serverPlayer.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(JSoundRegistry.TIME_ERASE_EXIT.get()),
                    SoundSource.PLAYERS, attacker.getX(), attacker.getY(), attacker.getZ(), 1, 1, 0));
        }
    }

    @Override
    protected @NonNull TimeEraseMove<A> getThis() {
        return this;
    }

    @Override
    public @NonNull TimeEraseMove<A> copy() {
        return copyExtras(new TimeEraseMove<>(getCooldown(), getWindup(), getDuration(), getMoveDistance(), getErasureDuration()));
    }

    public static class Type extends AbstractMove.Type<TimeEraseMove<?>> {
        public static final Type INSTANCE = new Type();

        @Override
        protected @NonNull App<RecordCodecBuilder.Mu<TimeEraseMove<?>>, TimeEraseMove<?>> buildCodec(RecordCodecBuilder.Instance<TimeEraseMove<?>> instance) {
            return baseDefault(instance).and(Codec.INT.fieldOf("erasure_duration").forGetter(TimeEraseMove::getErasureDuration))
                    .apply(instance, applyExtras(TimeEraseMove::new));
        }
    }
}
