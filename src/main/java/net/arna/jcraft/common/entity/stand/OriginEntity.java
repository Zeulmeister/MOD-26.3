package net.arna.jcraft.common.entity.stand;

import com.mojang.datafixers.util.Either;
import it.unimi.dsi.fastutil.ints.IntSet;
import lombok.NonNull;
import mod.azure.azurelib.animation.dispatch.command.AzCommand;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehaviors;
import net.arna.jcraft.JCraft;
import net.arna.jcraft.api.Attacks;
import net.arna.jcraft.api.attack.MoveMap;
import net.arna.jcraft.api.attack.MoveSet;
import net.arna.jcraft.api.attack.MoveSetManager;
import net.arna.jcraft.api.attack.StateContainer;
import net.arna.jcraft.api.attack.enums.BlockableType;
import net.arna.jcraft.common.util.CooldownType;
import net.arna.jcraft.api.attack.enums.MoveClass;
import net.arna.jcraft.api.attack.enums.StunType;
import net.arna.jcraft.api.attack.moves.AbstractBarrageAttack;
import net.arna.jcraft.api.attack.moves.AbstractGrabAttack;
import net.arna.jcraft.api.attack.moves.AbstractMove;
import net.arna.jcraft.api.attack.moves.AbstractTimeStopMove;
import net.arna.jcraft.api.component.living.CommonHitPropertyComponent;
import net.arna.jcraft.api.component.living.CommonStandComponent;
import net.arna.jcraft.api.registry.JItemRegistry;
import net.arna.jcraft.api.registry.JSoundRegistry;
import net.arna.jcraft.api.registry.JStandTypeRegistry;
import net.arna.jcraft.api.stand.IFlightCapable;
import net.arna.jcraft.api.stand.IIceLanceCapable;
import net.arna.jcraft.api.stand.IInhaleCapable;
import net.arna.jcraft.api.stand.IInversionCapable;
import net.arna.jcraft.api.stand.IIronCapable;
import net.arna.jcraft.api.stand.IOverwriteCapable;
import net.arna.jcraft.api.stand.IPoisonCapsuleCapable;
import net.arna.jcraft.api.stand.IRevolverCapable;
import net.arna.jcraft.api.stand.ITimeAccelCapable;
import net.arna.jcraft.api.stand.ITimeEraseCapable;
import net.arna.jcraft.api.stand.StandData;
import net.arna.jcraft.api.stand.StandEntity;
import net.arna.jcraft.api.stand.StandInfo;
import net.arna.jcraft.api.stand.SummonData;
import net.arna.jcraft.common.attack.actions.LungeAction;
import net.arna.jcraft.common.attack.core.MoveMapImpl;
import net.arna.jcraft.common.attack.moves.kingcrimson.TimeEraseMove;
import net.arna.jcraft.common.attack.moves.shared.MainBarrageAttack;
import net.arna.jcraft.common.attack.moves.shared.GrabAttack;
import net.arna.jcraft.common.attack.moves.shared.SimpleAttack;
import net.arna.jcraft.common.attack.moves.shared.SimpleMultiHitAttack;
import net.arna.jcraft.common.attack.moves.shared.SimpleUppercutAttack;
import net.arna.jcraft.common.attack.moves.shared.TimeSkipMove;
import net.arna.jcraft.common.attack.moves.shared.TimeStopMove;
import net.arna.jcraft.common.attack.moves.shared.TossChargeMove;
import net.arna.jcraft.common.attack.moves.shared.TossMove;
import net.arna.jcraft.common.config.JServerConfig;
import net.arna.jcraft.common.entity.projectile.LargeIcicleProjectile;
import net.arna.jcraft.common.stand.OriginParticleEffects;
import net.arna.jcraft.common.stand.OriginSkillCatalog;
import net.arna.jcraft.common.stand.OriginSynergy;
import net.arna.jcraft.common.stand.OriginTimeAccelSupport;
import net.arna.jcraft.common.util.JParticleType;
import net.arna.jcraft.common.util.StandAnimationState;
import net.arna.jcraft.platform.JComponentPlatformUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Origin Stand: obsidian-armored sovereign with violet aura that can dynamically
 * bind and wield compatible moves from any Stand in the Origin Arsenal.
 */
public class OriginEntity extends StandEntity<OriginEntity, OriginEntity.State>
        implements ITimeEraseCapable, ITimeAccelCapable, IOverwriteCapable, IFlightCapable, IInhaleCapable,
        IIronCapable, IPoisonCapsuleCapable, IIceLanceCapable, IRevolverCapable, IInversionCapable {

    public static final MoveSet<OriginEntity, State> MOVESET = MoveSetManager.create(
            JStandTypeRegistry.ORIGIN, OriginEntity::registerMoves, OriginEntity.class, State.class);

    public static final SimpleUppercutAttack<OriginEntity> ABYSSAL_UPPERCUT = new SimpleUppercutAttack<OriginEntity>(
            0, 6, 12, 0.85f, 5.5f, 16, 1.5f, 0.45f, 0.2f, 0.65f)
            .withAnim(State.UPPERCUT)
            .withSound(JSoundRegistry.ORIGIN_LIGHT)
            .withImpactSound(JSoundRegistry.IMPACT_1)
            .withHitAnimation(CommonHitPropertyComponent.HitAnimation.HIGH)
            .withExtraHitBox(0.0, 0.35, 1.25)
            .withHitSpark(JParticleType.HIT_SPARK_2)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.abyssal_uppercut.name"),
                    Component.translatable("move.jcraft.origin.default.abyssal_uppercut.description")
            );

    public static final SimpleAttack<OriginEntity> LIGHT_FOLLOWUP = new SimpleAttack<OriginEntity>(
            0, 6, 11, 0.90f, 5.8f, 10, 1.6f, 0.95f, -0.15f)
            .withAnim(State.LIGHT_FOLLOWUP)
            .withSound(JSoundRegistry.ORIGIN_LIGHT)
            .withImpactSound(JSoundRegistry.IMPACT_5)
            .withHitAnimation(CommonHitPropertyComponent.HitAnimation.CRUSH)
            .withExtraHitBox(0.35, 0.0, 1.15)
            .withLaunch()
            .withShockwaves()
            .withBlockStun(5)
            .withHitSpark(JParticleType.HIT_SPARK_3)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.light_followup.name"),
                    Component.translatable("move.jcraft.origin.default.light_followup.description")
            );

    public static final SimpleAttack<OriginEntity> LIGHT = new SimpleAttack<OriginEntity>(
            10, 4, 9, 0.85f, 4.5f, 12, 1.5f, 0.25f, 0.1f)
            .withFollowup(LIGHT_FOLLOWUP)
            .withCrouchingVariant(ABYSSAL_UPPERCUT)
            .withSound(JSoundRegistry.ORIGIN_LIGHT)
            .withImpactSound(JSoundRegistry.IMPACT_1)
            .withHitAnimation(CommonHitPropertyComponent.HitAnimation.LOW)
            .withHitSpark(JParticleType.HIT_SPARK_2)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.light.name"),
                    Component.translatable("move.jcraft.origin.default.light.description")
            );

    public static final SimpleAttack<OriginEntity> GRAVITY_SLAM = new SimpleAttack<OriginEntity>(
            60, 12, 20, 0.95f, 8.5f, 22, 2.65f, 1.15f, -0.35f)
            .withAnim(State.GRAB_HIT)
            .withSound(JSoundRegistry.ORIGIN_GRAB_HIT)
            .withImpactSound(JSoundRegistry.IMPACT_10)
            .withHitSpark(JParticleType.HIT_SPARK_3)
            .withHitAnimation(CommonHitPropertyComponent.HitAnimation.CRUSH)
            .withBlockableType(BlockableType.NON_BLOCKABLE)
            .withExtraHitBox(0.0, -0.25, 2.35)
            .withArmor(2)
            .withShockwaves()
            .withLaunch()
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.gravity_slam.name"),
                    Component.translatable("move.jcraft.origin.default.gravity_slam.description")
            );

    public static final SimpleAttack<OriginEntity> HEAVY = new SimpleAttack<OriginEntity>(
            52, 15, 25, 1.0f, 9.5f, 24, 1.85f, 1.25f, 0.0f)
            .withCrouchingVariant(GRAVITY_SLAM)
            .withSound(JSoundRegistry.ORIGIN_HEAVY)
            .withImpactSound(JSoundRegistry.IMPACT_9)
            .withHitAnimation(CommonHitPropertyComponent.HitAnimation.CRUSH)
            .withExtraHitBox(0.0, 0.0, 1.35)
            .withHitSpark(JParticleType.HIT_SPARK_3)
            .withBlockableType(BlockableType.NON_BLOCKABLE)
            .withArmor(2)
            .withShockwaves()
            .withLaunch()
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.heavy.name"),
                    Component.translatable("move.jcraft.origin.default.heavy.description")
            );

    public static final MainBarrageAttack<OriginEntity> BARRAGE = new MainBarrageAttack<OriginEntity>(
            120, 0, 42, 0.85f, 1.15f, 30, 2.0f, 0.22f, 0.0f, 3, Blocks.OBSIDIAN.defaultDestroyTime())
            .withSound(JSoundRegistry.ORIGIN_BARRAGE)
            .withImpactSound(JSoundRegistry.IMPACT_3)
            .withHitSpark(JParticleType.HIT_SPARK_2)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.barrage.name"),
                    Component.translatable("move.jcraft.origin.default.barrage.description")
            );

    public static final SimpleAttack<OriginEntity> SPECIAL1 = new SimpleAttack<OriginEntity>(
            120, 9, 17, 1.0f, 7.0f, 20, 1.85f, 0.45f, 0.1f)
            .withInitAction(LungeAction.lunge(0.65f, 0.05f).isNotFree())
            .withSound(JSoundRegistry.ORIGIN_SPECIAL1)
            .withImpactSound(JSoundRegistry.IMPACT_5)
            .withHitAnimation(CommonHitPropertyComponent.HitAnimation.HIGH)
            .withExtraHitBox(0.95, 0.1, 1.15)
            .withHitSpark(JParticleType.HIT_SPARK_3)
            .withBlockableType(BlockableType.NON_BLOCKABLE_EFFECTS_ONLY)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.special1.name"),
                    Component.translatable("move.jcraft.origin.default.special1.description")
            );

    public static final SimpleMultiHitAttack<OriginEntity> SPECIAL2 = new SimpleMultiHitAttack<OriginEntity>(
            150, 22, 0.95f, 2.8f, 14, 1.85f, 0.3f, 0.1f, IntSet.of(6, 12, 18))
            .withSound(JSoundRegistry.ORIGIN_SPECIAL2)
            .withImpactSound(JSoundRegistry.IMPACT_3)
            .withHitAnimation(CommonHitPropertyComponent.HitAnimation.LOW)
            .withHitSpark(JParticleType.HIT_SPARK_2)
            .withStunType(StunType.UNBURSTABLE)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.special2.name"),
                    Component.translatable("move.jcraft.origin.default.special2.description")
            );

    public static final SimpleAttack<OriginEntity> GRAB_HIT = new SimpleAttack<OriginEntity>(
            0, 12, 20, 0.95f, 7.5f, 22, 1.75f, 1.1f, 0.0f)
            .withSound(JSoundRegistry.ORIGIN_GRAB_HIT)
            .withImpactSound(JSoundRegistry.IMPACT_10)
            .withHitSpark(JParticleType.HIT_SPARK_3)
            .withLaunch()
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.grab_hit.name"),
                    Component.translatable("move.jcraft.origin.default.grab_hit.description")
            );

    public static final GrabAttack<OriginEntity, State> SPECIAL3 = new GrabAttack<OriginEntity, State>(
            200, 10, 20, 0.95f, 2.5f, 20, 1.6f, 0.0f, 0.1f, GRAB_HIT, StateContainer.of(State.GRAB_HIT))
            .withSound(JSoundRegistry.ORIGIN_GRAB)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.special3.name"),
                    Component.translatable("move.jcraft.origin.default.special3.description")
            );

    public static final TimeStopMove<OriginEntity> ULTIMATE = new TimeStopMove<OriginEntity>(
            900, 24, 34, Either.right(JServerConfig.ORIGIN_TIME_STOP_DURATION))
            .withSound(JSoundRegistry.ORIGIN_ULT)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.ultimate.name"),
                    Component.translatable("move.jcraft.origin.default.ultimate.description")
            );

    public static final TimeSkipMove<OriginEntity> UTILITY = new TimeSkipMove<OriginEntity>(
            180, 14.0, 2, 2, 1.5f)
            .withoutUltCooldownLock()
            .withSound(JSoundRegistry.TIME_SKIP)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.utility.name"),
                    Component.translatable("move.jcraft.origin.default.utility.description")
            );

    public static final TossMove<OriginEntity> TOSS = new TossMove<OriginEntity>(0, 6, 12, 1.0f, 0.25f, 0.5f)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.toss.name"),
                    Component.translatable("move.jcraft.origin.default.toss.description")
            );

    public static final TossChargeMove<OriginEntity> TOSS_CHARGE = new TossChargeMove<OriginEntity>(
            70, 21, 40, 1.4f, 10)
            .withFollowup(TOSS)
            .withInfo(
                    Component.translatable("move.jcraft.origin.default.item_toss.name"),
                    Component.translatable("move.jcraft.origin.default.item_toss.description")
            );

    public static final StandData DATA = StandData.builder()
            .idleRotation(-45f)
            .evolution(true)
            .info(StandInfo.builder()
                    .name(Component.translatable("entity.jcraft.origin"))
                    .proCount(4)
                    .conCount(1)
                    .freeSpace(Component.translatable("entity.jcraft.origin.info.freeSpace"))
                    .skinName(Component.translatable("entity.jcraft.origin.skin1"))
                    .skinName(Component.translatable("entity.jcraft.origin.skin2"))
                    .skinName(Component.translatable("entity.jcraft.origin.skin3"))
                    .skinName(Component.translatable("entity.jcraft.origin.skin4"))
                    .skinName(Component.translatable("entity.jcraft.origin.skin5"))
                    .build())
            .summonData(SummonData.of(JSoundRegistry.ORIGIN_SUMMON).withAnimDuration(24))
            .build()
            .withObtainable(true);

    private static final EntityDataAccessor<Integer> TIME_ERASE_TIME = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACCEL_TIME = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SPEEDOMETER = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> AFTER_IMAGE = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> OVERWRITE_TYPE = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLIGHT_TIME = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INHALE_TIME = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CUSTOM_GLOW_RGB = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> IRON = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> METALLICA_INVISIBLE = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<BlockPos>> SIPHON_POS = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<String> BORROWED_ANIM = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> TS_WINDUP_AIR_HOLD = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SOVEREIGN_FLIGHT = SynchedEntityData.defineId(OriginEntity.class, EntityDataSerializers.BOOLEAN);

    private static final Map<String, AzCommand> BORROWED_COMMAND_CACHE = new ConcurrentHashMap<>();
    private static volatile Predicate<OriginEntity> localFirstPersonPredicate = origin -> false;
    private static volatile Predicate<OriginEntity> localPilotSqueezedPredicate = origin -> false;

    private static final Identifier SYNERGY_SPEED_MODIFIER_ID = JCraft.id("origin_synergy_speed");
    private static final AttributeModifier SYNERGY_SPEED_MODIFIER = new AttributeModifier(
            SYNERGY_SPEED_MODIFIER_ID, 0.12, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final Identifier SYNERGY_KB_RES_MODIFIER_ID = JCraft.id("origin_synergy_kb_res");
    private static final AttributeModifier SYNERGY_KB_RES_MODIFIER = new AttributeModifier(
            SYNERGY_KB_RES_MODIFIER_ID, 0.25, AttributeModifier.Operation.ADD_VALUE);

    private int appliedLoadoutVersion = -1;
    private boolean appliedFreeBinds = true;
    private int appliedMaxUltimates = -1;
    private int appliedCatalogGeneration = -1;
    private boolean appliedSandboxMode = false;
    private final EnumMap<MoveClass, OriginSkillCatalog.SkillEntry> activeSkills = new EnumMap<>(MoveClass.class);
    private final Map<AbstractMove<?, ?>, String> borrowedAnimByMove = new IdentityHashMap<>();
    private final List<Inversion> inversions = new ArrayList<>();
    private OriginSynergy.SynergySummary activeSynergies = OriginSynergy.SynergySummary.EMPTY;
    private boolean uiPreview = false;
    private boolean wasAccelStepBoosted = false;
    private int bisectChargeTime = 0;
    private AbstractPurpleHazeEntity.PoisonType poisonType = AbstractPurpleHazeEntity.PoisonType.HARMING;
    private WeakReference<LargeIcicleProjectile> lastLargeIcicle = new WeakReference<>(null);

    public OriginEntity(final Level world) {
        super(JStandTypeRegistry.ORIGIN.get(), world);

        auraColors = new Vector3f[]{
                new Vector3f(0.64f, 0.16f, 1.00f),
                new Vector3f(0.96f, 0.14f, 0.24f),
                new Vector3f(0.14f, 0.86f, 1.00f),
                new Vector3f(1.00f, 0.80f, 0.16f),
                new Vector3f(0.86f, 0.90f, 0.98f),
                new Vector3f(1.00f, 0.84f, 0.20f)
        };
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TIME_ERASE_TIME, 0);
        builder.define(ACCEL_TIME, 0);
        builder.define(SPEEDOMETER, 0);
        builder.define(AFTER_IMAGE, false);
        builder.define(OVERWRITE_TYPE, 0);
        builder.define(FLIGHT_TIME, 0);
        builder.define(INHALE_TIME, 0);
        builder.define(CUSTOM_GLOW_RGB, -1);
        builder.define(IRON, 80.0f);
        builder.define(METALLICA_INVISIBLE, false);
        builder.define(SIPHON_POS, Optional.empty());
        builder.define(BORROWED_ANIM, "");
        builder.define(TS_WINDUP_AIR_HOLD, false);
        builder.define(SOVEREIGN_FLIGHT, false);
    }

    public boolean isSovereignFlight() {
        return entityData.get(SOVEREIGN_FLIGHT);
    }

    public void setSovereignFlight(final boolean enabled) {
        entityData.set(SOVEREIGN_FLIGHT, enabled);
    }

    public boolean isTimeStopWindupAirHold() {
        return entityData.get(TS_WINDUP_AIR_HOLD);
    }

    public void setTimeStopWindupAirHold(final boolean hold) {
        if (entityData.get(TS_WINDUP_AIR_HOLD) != hold) {
            entityData.set(TS_WINDUP_AIR_HOLD, hold);
        }
    }

    /**
     * Checks whether the player should be suspended in midair during Time Stop windup
     * (including the tick immediately following a warp before {@code onGround} updates).
     */
    public static boolean isPlayerAirborneForTimeStopHold(final @Nullable Player player) {
        if (player == null || player.isCreative() || player.isSpectator()) {
            return false;
        }
        return !player.onGround()
                || player.level().noCollision(player, player.getBoundingBox().move(0.0, -0.15, 0.0));
    }

    /**
     * Returns true when Origin is actively suspending its user in midair during Time Stop windup.
     */
    public static boolean isHoldingUserForTimeStopWindup(final @Nullable LivingEntity entity) {
        return entity != null
                && entity.isAlive()
                && net.arna.jcraft.common.util.JUtils.getStand(entity) instanceof OriginEntity origin
                && origin.isAlive()
                && origin.isTimeStopWindupAirHold();
    }

    public String getBorrowedAnim() {
        return entityData.get(BORROWED_ANIM);
    }

    public void setBorrowedAnim(final @Nullable String anim) {
        final String clean = anim == null ? "" : anim;
        if (!Objects.equals(entityData.get(BORROWED_ANIM), clean)) {
            entityData.set(BORROWED_ANIM, clean);
        }
    }

    public static void setLocalFirstPersonPredicate(final @Nullable Predicate<OriginEntity> predicate) {
        localFirstPersonPredicate = predicate != null ? predicate : origin -> false;
    }

    public static void setLocalPilotSqueezedPredicate(final @Nullable Predicate<OriginEntity> predicate) {
        localPilotSqueezedPredicate = predicate != null ? predicate : origin -> false;
    }

    private boolean isLocalFirstPersonView() {
        return localFirstPersonPredicate.test(this);
    }

    public boolean isPlayingBorrowedAnim() {
        final State state = getState();
        return !getBorrowedAnim().isEmpty()
                && state != State.IDLE
                && state != State.BLOCK
                && state != State.BARRAGE;
    }

    public static AzCommand getOrCreateBorrowedCommand(final String encoded) {
        return BORROWED_COMMAND_CACHE.computeIfAbsent(encoded, key -> {
            final OriginSkillCatalog.BorrowedAnimSpec spec = OriginSkillCatalog.BorrowedAnimSpec.parse(key);
            final var behavior = (spec != null && spec.looping())
                    ? AzPlayBehaviors.LOOP
                    : AzPlayBehaviors.PLAY_ONCE;
            return Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, key, behavior);
        });
    }

    public int getCustomGlowRgb() {
        return entityData.get(CUSTOM_GLOW_RGB);
    }

    public void setCustomGlowRgb(final int rgb) {
        entityData.set(CUSTOM_GLOW_RGB, rgb < 0 ? -1 : (rgb & 0xFFFFFF));
    }

    public boolean hasCustomGlowRgb() {
        return getCustomGlowRgb() >= 0;
    }

    public OriginSynergy.SynergySummary getActiveSynergies() {
        return activeSynergies;
    }

    public float getSynergyProjectileDamageMultiplier() {
        return OriginSynergy.computeProjectileDamageMultiplier(activeSynergies);
    }

    public boolean isUiPreview() {
        return uiPreview;
    }

    public void setUiPreview(final boolean uiPreview) {
        this.uiPreview = uiPreview;
    }

    @Override
    public Vector3f getAuraColor() {
        int rgb = getCustomGlowRgb();
        if (rgb >= 0) {
            return new Vector3f(
                    ((rgb >> 16) & 0xFF) / 255.0f,
                    ((rgb >> 8) & 0xFF) / 255.0f,
                    (rgb & 0xFF) / 255.0f
            );
        }
        return super.getAuraColor();
    }

    private static void registerMoves(final MoveMap<OriginEntity, State> moves) {
        moves.registerImmediate(MoveClass.LIGHT, LIGHT, State.LIGHT);
        moves.registerImmediate(MoveClass.HEAVY, HEAVY, State.HEAVY);
        moves.register(MoveClass.BARRAGE, BARRAGE, State.BARRAGE);

        moves.register(MoveClass.SPECIAL1, SPECIAL1, State.SPECIAL1);
        moves.register(MoveClass.SPECIAL2, SPECIAL2, State.SPECIAL2);
        moves.register(MoveClass.SPECIAL3, SPECIAL3, State.SPECIAL3);
        moves.register(MoveClass.ULTIMATE, ULTIMATE, State.TIME_STOP);

        moves.register(MoveClass.UTILITY, UTILITY, State.UTILITY);
        moves.register(MoveClass.TOSS, TOSS_CHARGE, State.ITEM_TOSS_CHARGE).withFollowup(State.ITEM_TOSS);
    }

    /**
     * Rebuilds the Stand's live {@link MoveMap} from the user's persisted Origin Arsenal loadout,
     * applying active {@link OriginSynergy} bonuses cleanly to copied moves and syncing Chroma RGB.
     */
    public void rebuildLoadoutFromUser(final CommonStandComponent userComp) {
        setCustomGlowRgb(userComp.getOriginGlowRgb());
        setSovereignFlight(userComp.isOriginSovereignFlight());
        boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        int maxUltimates = OriginSkillCatalog.getEffectiveMaxUltimates();
        boolean sandboxMode = JServerConfig.ORIGIN_SANDBOX_MODE.getValue();
        EnumMap<MoveClass, String> rawSlots = new EnumMap<>(MoveClass.class);
        for (MoveClass slot : MoveClass.values()) {
            rawSlots.put(slot, userComp.getOriginSlot(slot));
        }
        EnumMap<MoveClass, OriginSkillCatalog.SkillEntry> newActive =
                OriginSkillCatalog.sanitizeLoadout(rawSlots, freeBinds, maxUltimates);

        OriginSynergy.SynergySummary summary = OriginSynergy.evaluate(newActive.values());
        MoveMapImpl<OriginEntity, State> rebuilt = new MoveMapImpl<>();
        borrowedAnimByMove.clear();

        for (Map.Entry<MoveClass, OriginSkillCatalog.SkillEntry> e : newActive.entrySet()) {
            MoveClass slot = e.getKey();
            OriginSkillCatalog.SkillEntry resolved = e.getValue();

            AbstractMove<?, ?> copied = resolved.templateMove().copy();
            registerBorrowedAnimsForTree(
                    resolved.standId(),
                    resolved.sourceEntry().getAnimState(),
                    copied,
                    resolved.templateMove(),
                    resolved.sourceEntry());
            OriginSynergy.applyToMoveCopy(copied, resolved.category(), summary);
            AbstractGrabAttack.configureHitStateWithFallback(copied, State.class, State.GRAB_HIT);
            State mainState = OriginSkillCatalog.pickAnimState(slot, copied);
            CooldownType sourceCooldown = resolved.sourceEntry().getCooldownType();
            CooldownType cooldownType = resolveBoundCooldownType(slot, resolved.sourceSlot(), sourceCooldown, sandboxMode);

            MoveMap.Entry<OriginEntity, State> entry = registerCopiedMove(rebuilt, slot, copied, cooldownType, mainState);
            if (copied.getFollowup() != null) {
                CooldownType childSourceCd = resolved.sourceEntry().getFollowup() != null
                        ? resolved.sourceEntry().getFollowup().getCooldownType()
                        : sourceCooldown;
                entry.withFollowup(
                        resolveBoundCooldownType(slot, resolved.sourceSlot(), childSourceCd, sandboxMode),
                        OriginSkillCatalog.pickAnimState(slot, copied.getFollowup()));
            }
            if (copied.getCrouchingVariant() != null) {
                CooldownType childSourceCd = resolved.sourceEntry().getCrouchingVariant() != null
                        ? resolved.sourceEntry().getCrouchingVariant().getCooldownType()
                        : sourceCooldown;
                entry.withCrouchingVariant(
                        resolveBoundCooldownType(slot, resolved.sourceSlot(), childSourceCd, sandboxMode),
                        OriginSkillCatalog.pickAnimState(slot, copied.getCrouchingVariant()));
            }
            if (copied.getAerialVariant() != null) {
                CooldownType childSourceCd = resolved.sourceEntry().getAerialVariant() != null
                        ? resolved.sourceEntry().getAerialVariant().getCooldownType()
                        : sourceCooldown;
                entry.withAerialVariant(
                        resolveBoundCooldownType(slot, resolved.sourceSlot(), childSourceCd, sandboxMode),
                        OriginSkillCatalog.pickAnimState(slot, copied.getAerialVariant()));
            }
        }

        if (!newActive.isEmpty()) {
            getMoveMap().copyFrom(rebuilt, true);
            activeSkills.clear();
            activeSkills.putAll(newActive);
        }
        activeSynergies = summary;
        if (!level().isClientSide() && hasUser()) {
            syncUserSynergyAttributes(getUser(), true);
        }
        appliedLoadoutVersion = userComp.getOriginLoadoutVersion();
        appliedFreeBinds = freeBinds;
        appliedMaxUltimates = maxUltimates;
        appliedCatalogGeneration = OriginSkillCatalog.getCatalogGeneration();
        appliedSandboxMode = sandboxMode;
    }

    private void registerBorrowedAnimsForTree(
            final Identifier sourceStandId,
            final @Nullable Enum<?> fallbackSourceState,
            final @Nullable AbstractMove<?, ?> copied,
            final @Nullable AbstractMove<?, ?> template,
            final @Nullable MoveMap.Entry<?, ?> sourceEntry) {
        if (copied == null) {
            return;
        }
        final Enum<?> resolvedState = fallbackSourceState != null
                ? fallbackSourceState
                : (template != null ? template.getAnimation() : copied.getAnimation());
        final OriginSkillCatalog.BorrowedAnimSpec spec =
                OriginSkillCatalog.extractBorrowedAnim(sourceStandId, resolvedState, copied);
        if (spec != null) {
            final String encoded = spec.encode();
            borrowedAnimByMove.put(copied, encoded);
            if (copied.getOriginalMove() != null) {
                borrowedAnimByMove.put(copied.getOriginalMove(), encoded);
            }
        }
        if (copied.getFollowup() != null) {
            final MoveMap.Entry<?, ?> childEntry = sourceEntry != null ? sourceEntry.getFollowup() : null;
            final Enum<?> childState = childEntry != null
                    ? childEntry.getAnimState()
                    : (template != null && template.getFollowup() != null ? template.getFollowup().getAnimation() : null);
            registerBorrowedAnimsForTree(
                    sourceStandId,
                    childState,
                    copied.getFollowup(),
                    template != null ? template.getFollowup() : null,
                    childEntry);
        }
        if (copied.getCrouchingVariant() != null) {
            final MoveMap.Entry<?, ?> childEntry = sourceEntry != null ? sourceEntry.getCrouchingVariant() : null;
            final Enum<?> childState = childEntry != null
                    ? childEntry.getAnimState()
                    : (template != null && template.getCrouchingVariant() != null ? template.getCrouchingVariant().getAnimation() : null);
            registerBorrowedAnimsForTree(
                    sourceStandId,
                    childState,
                    copied.getCrouchingVariant(),
                    template != null ? template.getCrouchingVariant() : null,
                    childEntry);
        }
        if (copied.getAerialVariant() != null) {
            final MoveMap.Entry<?, ?> childEntry = sourceEntry != null ? sourceEntry.getAerialVariant() : null;
            final Enum<?> childState = childEntry != null
                    ? childEntry.getAnimState()
                    : (template != null && template.getAerialVariant() != null ? template.getAerialVariant().getAnimation() : null);
            registerBorrowedAnimsForTree(
                    sourceStandId,
                    childState,
                    copied.getAerialVariant(),
                    template != null ? template.getAerialVariant() : null,
                    childEntry);
        }
        if (copied.getFinisher() != null && copied.getFinisher().right() != null) {
            final AbstractMove<?, ?> finCopied = copied.getFinisher().right();
            final AbstractMove<?, ?> finTemplate = (template != null && template.getFinisher() != null)
                    ? template.getFinisher().right()
                    : null;
            final Enum<?> finState = finTemplate != null ? finTemplate.getAnimation() : finCopied.getAnimation();
            registerBorrowedAnimsForTree(sourceStandId, finState, finCopied, finTemplate, null);
        }
        if (copied instanceof AbstractGrabAttack<?, ?, ?> copiedGrab && copiedGrab.getHitMove() != null) {
            final AbstractGrabAttack<?, ?, ?> templateGrab = (template instanceof AbstractGrabAttack<?, ?, ?> tg) ? tg : null;
            final Enum<?> grabHitState = templateGrab != null && templateGrab.getHitState() != null
                    ? templateGrab.getHitState().getValue()
                    : null;
            registerBorrowedAnimsForTree(
                    sourceStandId,
                    grabHitState,
                    copiedGrab.getHitMove(),
                    templateGrab != null ? templateGrab.getHitMove() : null,
                    null);
        }
    }

    @Override
    public void onMoveSetReload(final net.arna.jcraft.api.attack.MoveSet<OriginEntity, State> moveSet) {
        super.onMoveSetReload(moveSet);
        // StandEntity.<init> invokes registerListener() -> onMoveSetReload() before OriginEntity fields initialize.
        if (activeSkills == null) {
            return;
        }
        OriginSkillCatalog.invalidateCache();
        appliedLoadoutVersion = -1;
        appliedCatalogGeneration = -1;
        activeSkills.clear();
        if (hasUser()) {
            rebuildLoadoutFromUser(JComponentPlatformUtils.getStandComponent(getUserOrThrow()));
        }
    }

    public static @Nullable CooldownType resolveBoundCooldownType(
            final MoveClass targetSlot,
            final MoveClass sourceSlot,
            final @Nullable CooldownType sourceCooldown) {
        return OriginSkillCatalog.resolveBoundCooldownType(targetSlot, sourceSlot, sourceCooldown);
    }

    public static @Nullable CooldownType resolveBoundCooldownType(
            final MoveClass targetSlot,
            final MoveClass sourceSlot,
            final @Nullable CooldownType sourceCooldown,
            final boolean independentSlotCooldowns) {
        return OriginSkillCatalog.resolveBoundCooldownType(targetSlot, sourceSlot, sourceCooldown, independentSlotCooldowns);
    }

    @SuppressWarnings("unchecked")
    private static MoveMap.Entry<OriginEntity, State> registerCopiedMove(
            MoveMap<OriginEntity, State> map,
            MoveClass slot,
            AbstractMove<?, ?> move,
            @Nullable CooldownType cooldownType,
            State animState) {
        return map.register(slot, (AbstractMove<?, ? super OriginEntity>) move, cooldownType, animState);
    }

    public @Nullable OriginSkillCatalog.SkillEntry getEquippedSkill(MoveClass slot) {
        return activeSkills.get(slot);
    }

    @Override
    protected void playSummonSound() {
        if (shouldNotPlaySummonSound()) {
            return;
        }
        int skin = getSkin();
        switch (skin) {
            case 1 -> {
                playBoundSound(JSoundRegistry.ORIGIN_SUMMON.get(), 1.0f, 0.86f);
                playBoundSound(SoundEvents.BLAZE_SHOOT, 0.55f, 0.65f);
            }
            case 2 -> {
                playBoundSound(JSoundRegistry.ORIGIN_SUMMON.get(), 1.0f, 1.15f);
                playBoundSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.95f, 1.25f);
            }
            case 3 -> {
                playBoundSound(JSoundRegistry.ORIGIN_SUMMON.get(), 1.0f, 0.94f);
                playBoundSound(SoundEvents.BEACON_ACTIVATE, 0.65f, 1.15f);
            }
            case 4 -> {
                playBoundSound(JSoundRegistry.ORIGIN_SUMMON.get(), 1.1f, 0.64f);
                playBoundSound(SoundEvents.WITHER_SHOOT, 0.65f, 0.52f);
                playBoundSound(SoundEvents.SOUL_ESCAPE.value(), 1.0f, 0.58f);
            }
            case 5 -> {
                playBoundSound(JSoundRegistry.ORIGIN_SUMMON.get(), 1.0f, 1.26f);
                playBoundSound(SoundEvents.BEACON_ACTIVATE, 0.85f, 1.48f);
                playBoundSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.55f);
                playBoundSound(SoundEvents.BELL_RESONATE, 0.55f, 1.40f);
            }
            default -> {
                playBoundSound(JSoundRegistry.ORIGIN_SUMMON.get(), 1.0f, 1.0f);
                playBoundSound(SoundEvents.ENDERMAN_TELEPORT, 0.45f, 0.72f);
            }
        }
    }

    private void syncUserSynergyAttributes(@Nullable LivingEntity target, boolean active) {
        if (target == null || level().isClientSide()) {
            return;
        }
        boolean wantSpeed = active && activeSynergies.isActive(OriginSynergy.SynergyType.PHANTOM_TEMPEST);
        AttributeInstance speedAttr = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            if (wantSpeed) {
                if (!speedAttr.hasModifier(SYNERGY_SPEED_MODIFIER_ID)) {
                    speedAttr.addTransientModifier(SYNERGY_SPEED_MODIFIER);
                }
            } else if (speedAttr.hasModifier(SYNERGY_SPEED_MODIFIER_ID)) {
                speedAttr.removeModifier(SYNERGY_SPEED_MODIFIER_ID);
            }
        }

        boolean wantKb = active && activeSynergies.isActive(OriginSynergy.SynergyType.OBSIDIAN_JUGGERNAUT);
        AttributeInstance kbAttr = target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kbAttr != null) {
            if (wantKb) {
                if (!kbAttr.hasModifier(SYNERGY_KB_RES_MODIFIER_ID)) {
                    kbAttr.addTransientModifier(SYNERGY_KB_RES_MODIFIER);
                }
            } else if (kbAttr.hasModifier(SYNERGY_KB_RES_MODIFIER_ID)) {
                kbAttr.removeModifier(SYNERGY_KB_RES_MODIFIER_ID);
            }
        }
    }

    @Override
    public boolean initMove(final MoveClass moveClass) {
        if (tryFollowUp(moveClass, moveClass)) {
            return true;
        }
        if (super.initMove(moveClass)) {
            return true;
        }
        if (canAttack() && getTETime() > 0) {
            MoveMap.Entry<OriginEntity, State> first = getFirstValidEntry(moveClass);
            if (first != null && first.getMove() instanceof TimeEraseMove<?> te) {
                te.cancelTE(this);
                return true;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        if (hasUser() && getUser() != null) {
            CommonStandComponent userComp = JComponentPlatformUtils.getStandComponent(getUser());
            boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
            int maxUltimates = OriginSkillCatalog.getEffectiveMaxUltimates();
            boolean sandboxMode = JServerConfig.ORIGIN_SANDBOX_MODE.getValue();
            if (appliedLoadoutVersion != userComp.getOriginLoadoutVersion()
                    || appliedFreeBinds != freeBinds
                    || appliedMaxUltimates != maxUltimates
                    || appliedCatalogGeneration != OriginSkillCatalog.getCatalogGeneration()
                    || appliedSandboxMode != sandboxMode
                    || activeSkills.isEmpty()) {
                rebuildLoadoutFromUser(userComp);
            }
            if (!level().isClientSide()) {
                if (isSovereignFlight() != userComp.isOriginSovereignFlight()) {
                    setSovereignFlight(userComp.isOriginSovereignFlight());
                }
                syncUserSynergyAttributes(getUser(), true);
                if (tickCount % 10 == 0 && !isMetallicaInvisible() && getIron() < getMaxIron()) {
                    addIron(1.0f);
                }
            }
        }

        super.tick();

        if (hasUser() && getUser() != null) {
            wasAccelStepBoosted = OriginTimeAccelSupport.tick(this, getUser(), wasAccelStepBoosted);
        }

        if (!level().isClientSide() && isRemoteAndControllable()
                && hasUser() && getUser() instanceof Player userPlayer && userPlayer.isAlive()) {
            for (ItemEntity item : level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(3.5))) {
                if (!item.isRemoved() && !item.hasPickUpDelay()) {
                    item.playerTouch(userPlayer);
                }
            }
            for (ExperienceOrb orb : level().getEntitiesOfClass(ExperienceOrb.class, getBoundingBox().inflate(3.5))) {
                if (!orb.isRemoved()) {
                    orb.playerTouch(userPlayer);
                }
            }
        }

        if (!level().isClientSide() && hasUser() && getUser() != null && !inversions.isEmpty()) {
            LivingEntity user = getUser();
            for (int i = 0; i < inversions.size(); i++) {
                Inversion inversion = inversions.get(i);
                int time = inversion.time;
                inversion.time = time - 1;
                if (time < 1) {
                    LivingEntity target = inversion.entity;
                    if (target != null && target.isAlive()) {
                        Attacks.damage(this, inversion.damage, level().damageSources().mobAttack(user), target);
                        if (inversion.slow) {
                            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 1, true, false));
                        }
                    }
                    inversions.remove(i);
                    i--;
                }
            }
        }

        if (!level().isClientSide() && isTimeStopWindupAirHold()) {
            boolean stillWindingUp = getCurrentMove() instanceof AbstractTimeStopMove<?, ?> tsMove
                    && getMoveStun() >= tsMove.getWindupPoint()
                    && hasUser()
                    && getUser() != null
                    && getUser().isAlive()
                    && !net.arna.jcraft.common.tickable.Timestops.isUserOfActiveTimestop(getUser());
            if (!stillWindingUp) {
                setTimeStopWindupAirHold(false);
            } else {
                LivingEntity holder = getUser();
                holder.resetFallDistance();
                Vec3 vel = holder.getDeltaMovement();
                if (vel.y < 0.0) {
                    holder.setDeltaMovement(vel.x, 0.0, vel.z);
                    if (holder instanceof ServerPlayer sp) {
                        sp.syncVelocity = true;
                    }
                }
            }
        }

        if (level().isClientSide() && hasUser()) {
            OriginParticleEffects.tickClientParticles(this, isLocalFirstPersonView(), localPilotSqueezedPredicate.test(this));
        }
    }

    @Override
    public void desummon() {
        if (entityData.get(FLIGHT_TIME) > 0) {
            setFlightTime(0);
            if (hasUser() && getUserOrThrow() instanceof Player player && !player.isCreative() && !player.isSpectator()) {
                player.getAbilities().flying = false;
            }
            return;
        }
        desummon(true);
    }

    @Override
    public void desummon(final boolean playSound) {
        if (getCurrentMove() != null || getMoveStun() > 0) {
            return;
        }
        setTimeStopWindupAirHold(false);
        OriginTimeAccelSupport.cleanup(getUser(), wasAccelStepBoosted);
        wasAccelStepBoosted = false;
        syncUserSynergyAttributes(getUser(), false);
        if (playSound && !level().isClientSide()) {
            float pitch = switch (getSkin()) {
                case 1 -> 0.88f;
                case 2 -> 1.12f;
                case 3 -> 0.96f;
                case 4 -> 0.70f;
                case 5 -> 1.22f;
                default -> 1.0f;
            };
            playSound(JSoundRegistry.ORIGIN_DESUMMON.get(), 1.0f, pitch);
        }
        super.desummon(false);
    }

    @Override
    public void setMove(final AbstractMove<?, ? super OriginEntity> move, @Nullable State animState) {
        if (move instanceof net.arna.jcraft.common.attack.moves.shared.CounterMissMove<?> && animState == null) {
            animState = State.COUNTER_MISS;
        }
        String borrowed = "";
        if (move != null && move.getDuration() > 0 && !(move instanceof AbstractBarrageAttack<?, ?>)
                && animState != State.IDLE && animState != State.BLOCK && animState != State.BARRAGE) {
            String found = borrowedAnimByMove.get(move);
            if (found == null && move.getOriginalMove() != null) {
                found = borrowedAnimByMove.get(move.getOriginalMove());
            }
            if (found != null) {
                borrowed = found;
                if (animState == null) {
                    animState = OriginSkillCatalog.pickAnimState(MoveClass.SPECIAL1, move);
                }
            }
        }
        setBorrowedAnim(borrowed);
        if (!level().isClientSide()) {
            boolean shouldHoldAir = move instanceof AbstractTimeStopMove<?, ?> tsMove
                    && tsMove.getWindup() > 0
                    && hasUser()
                    && getUser() instanceof Player userPlayer
                    && isPlayerAirborneForTimeStopHold(userPlayer)
                    && !net.arna.jcraft.common.tickable.Timestops.isUserOfActiveTimestop(userPlayer);
            setTimeStopWindupAirHold(shouldHoldAir);
            if (shouldHoldAir && getUser() instanceof Player userPlayer) {
                Vec3 vel = userPlayer.getDeltaMovement();
                if (vel.y < 0.0) {
                    userPlayer.setDeltaMovement(vel.x, 0.0, vel.z);
                }
                userPlayer.syncVelocity = true;
                userPlayer.resetFallDistance();
            }
        }
        super.setMove(move, animState);
    }

    @Override
    public void cancelMove(final boolean offensiveCancel) {
        setTimeStopWindupAirHold(false);
        setBorrowedAnim("");
        super.cancelMove(offensiveCancel);
    }

    @Override
    public void setState(final State state) {
        if (state == State.IDLE || state == State.BLOCK || state == State.BARRAGE) {
            setBorrowedAnim("");
        }
        super.setState(state);
        if (!level().isClientSide() && state == State.COUNTER) {
            playBoundSound(JSoundRegistry.ORIGIN_COUNTER.get(), 1.0f, 1.0f);
        }
    }

    @Override
    public void setStateNoReset(final @Nullable State state) {
        if (state == State.IDLE || state == State.BLOCK || state == State.BARRAGE) {
            setBorrowedAnim("");
        }
        super.setStateNoReset(state);
    }

    @Override
    public void remove(@NonNull RemovalReason reason) {
        OriginTimeAccelSupport.cleanup(getUser(), wasAccelStepBoosted);
        wasAccelStepBoosted = false;
        syncUserSynergyAttributes(getUser(), false);
        if (getUser() instanceof Player player && player.getAbilities().flying && !player.isCreative() && !player.isSpectator()) {
            Abilities abilities = player.getAbilities();
            abilities.flying = false;
            abilities.mayfly = false;
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.send(new net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket(abilities));
            }
        }
        super.remove(reason);
    }

    @Override
    public int getTETime() {
        return entityData.get(TIME_ERASE_TIME);
    }

    @Override
    public void setTETime(int time) {
        entityData.set(TIME_ERASE_TIME, time);
    }

    @Override
    public int getAccelTime() {
        return entityData.get(ACCEL_TIME);
    }

    @Override
    public void setAccelTime(int time) {
        entityData.set(ACCEL_TIME, time);
    }

    @Override
    public int getSpeedometer() {
        return entityData.get(SPEEDOMETER);
    }

    @Override
    public void setSpeedometer(int speedometer) {
        entityData.set(SPEEDOMETER, speedometer);
    }

    @Override
    public boolean isAfterimage() {
        return entityData.get(AFTER_IMAGE);
    }

    @Override
    public void setAfterimage(boolean afterimage) {
        entityData.set(AFTER_IMAGE, afterimage);
    }

    @Override
    public int getOverwriteType() {
        return entityData.get(OVERWRITE_TYPE);
    }

    @Override
    public void setOverwriteType(int type) {
        entityData.set(OVERWRITE_TYPE, type);
    }

    @Override
    public int getFlightTime() {
        return isSovereignFlight() ? Math.max(20, entityData.get(FLIGHT_TIME)) : entityData.get(FLIGHT_TIME);
    }

    @Override
    public void setFlightTime(int time) {
        entityData.set(FLIGHT_TIME, time);
    }

    @Override
    public boolean shouldForceHoverOnAirborne() {
        return entityData.get(FLIGHT_TIME) > 0;
    }

    @Override
    public void addInversion(LivingEntity target, int time, float damage, boolean slow) {
        if (target != null) {
            inversions.add(new Inversion(time, damage, target, slow));
        }
    }

    @Override
    public int getInhaleTime() {
        return entityData.get(INHALE_TIME);
    }

    @Override
    public void setInhaleTime(int time) {
        entityData.set(INHALE_TIME, time);
    }

    @Override
    public float getIron() {
        return entityData.get(IRON);
    }

    @Override
    public void setIron(float iron) {
        entityData.set(IRON, Mth.clamp(iron, 0.0f, getMaxIron()));
    }

    @Override
    public void addIron(float add) {
        setIron(getIron() + add);
    }

    @Override
    public boolean drainIron(float cost) {
        float iron = getIron();
        if (iron < cost) {
            return false;
        }
        setIron(iron - cost);
        return true;
    }

    @Override
    public int getBisectChargeTime() {
        return bisectChargeTime;
    }

    @Override
    public void setBisectChargeTime(int time) {
        this.bisectChargeTime = time;
    }

    @Override
    public boolean isMetallicaInvisible() {
        return entityData.get(METALLICA_INVISIBLE);
    }

    @Override
    public void setMetallicaInvisible(boolean invisible) {
        entityData.set(METALLICA_INVISIBLE, invisible);
    }

    @Override
    public boolean isInvisible() {
        return super.isInvisible() || isMetallicaInvisible();
    }

    @Override
    public Optional<BlockPos> getSiphonPos() {
        return entityData.get(SIPHON_POS);
    }

    @Override
    public void setSiphonPos(Optional<BlockPos> pos) {
        entityData.set(SIPHON_POS, pos);
    }

    @Override
    public AbstractPurpleHazeEntity.PoisonType getPoisonType() {
        return poisonType;
    }

    @Override
    public void nextPoisonType() {
        AbstractPurpleHazeEntity.PoisonType[] vals = AbstractPurpleHazeEntity.PoisonType.values();
        poisonType = vals[(poisonType.ordinal() + 1) % vals.length];
    }

    @Override
    public @Nullable LargeIcicleProjectile getLastLargeIcicle() {
        return lastLargeIcicle.get();
    }

    @Override
    public void setLastLargeIcicle(@Nullable LargeIcicleProjectile icicle) {
        lastLargeIcicle = new WeakReference<>(icicle);
    }

    @Override
    public void equipRevolver() {
        setItemSlot(EquipmentSlot.MAINHAND, JItemRegistry.FV_REVOLVER.get().getDefaultInstance());
    }

    @Override
    public @NonNull OriginEntity getThis() {
        return this;
    }

    public enum State implements StandAnimationState<OriginEntity> {
        IDLE("idle", AzCommand.create(JCraft.BASE_CONTROLLER, "idle", AzPlayBehaviors.LOOP)),
        BLOCK("block", AzCommand.create(JCraft.BASE_CONTROLLER, "block", AzPlayBehaviors.LOOP)),
        LIGHT("light", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "light", AzPlayBehaviors.PLAY_ONCE)),
        HEAVY("heavy", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "heavy", AzPlayBehaviors.PLAY_ONCE)),
        BARRAGE("barrage", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "barrage", AzPlayBehaviors.LOOP)),
        SPECIAL1("special1", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "special1", AzPlayBehaviors.PLAY_ONCE)),
        SPECIAL2("special2", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "special2", AzPlayBehaviors.PLAY_ONCE)),
        SPECIAL3("special3", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "special3", AzPlayBehaviors.PLAY_ONCE)),
        UPPERCUT("uppercut", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "uppercut", AzPlayBehaviors.PLAY_ONCE)),
        COUNTER("counter", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "counter", AzPlayBehaviors.PLAY_ONCE)),
        COUNTER_MISS("counter_miss", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "counter_miss", AzPlayBehaviors.PLAY_ONCE)),
        GRAB("grab", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "grab", AzPlayBehaviors.PLAY_ONCE)),
        GRAB_HIT("grab_hit", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "grab_hit", AzPlayBehaviors.PLAY_ONCE)),
        ULTIMATE("ultimate", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "ultimate", AzPlayBehaviors.PLAY_ONCE)),
        LIGHT_FOLLOWUP("light_followup", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "light_followup", AzPlayBehaviors.PLAY_ONCE)),
        UTILITY("utility", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "utility", AzPlayBehaviors.PLAY_ONCE)),
        TIME_STOP("time_stop", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "time_stop", AzPlayBehaviors.PLAY_ONCE)),
        OVERWRITE("overwrite", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "overwrite", AzPlayBehaviors.PLAY_ONCE)),
        ITEM_TOSS_CHARGE("itemthrow_charge", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "itemthrow_charge", AzPlayBehaviors.PLAY_ONCE)),
        ITEM_TOSS("itemthrow", Attacks.createAnimationCommand(JCraft.BASE_CONTROLLER, "itemthrow", AzPlayBehaviors.PLAY_ONCE));

        private final String nativeClipName;
        private final AzCommand animator;

        State(final @NonNull String nativeClipName, final @NonNull AzCommand animator) {
            this.nativeClipName = nativeClipName;
            this.animator = animator;
        }

        public String getNativeClipName() {
            return nativeClipName;
        }

        @Override
        public void playAnimation(final @NonNull OriginEntity attacker) {
            if (this != IDLE && this != BLOCK && this != BARRAGE) {
                final String borrowed = attacker.getBorrowedAnim();
                if (!borrowed.isEmpty()) {
                    OriginEntity.getOrCreateBorrowedCommand(borrowed).sendForEntity(attacker);
                    return;
                }
            }
            animator.sendForEntity(attacker);
        }
    }

    @Override
    protected State[] getStateValues() {
        return State.values();
    }

    @Override
    public State getBlockState() {
        return State.BLOCK;
    }

    private static final class Inversion {
        private int time;
        private final float damage;
        private final LivingEntity entity;
        private final boolean slow;

        private Inversion(int time, float damage, LivingEntity entity, boolean slow) {
            this.time = time;
            this.damage = damage;
            this.entity = entity;
            this.slow = slow;
        }
    }
}
