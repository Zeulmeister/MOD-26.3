package net.arna.jcraft.client.renderer.entity.stands;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import lombok.NonNull;
import mod.azure.azurelib.animation.cache.AzBakedAnimationCache;
import mod.azure.azurelib.animation.primitive.AzBakedAnimation;
import mod.azure.azurelib.animation.primitive.AzBakedAnimations;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzBufferSource;
import mod.azure.azurelib.render.AzLayerRenderer;
import mod.azure.azurelib.render.AzRendererPipeline;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import net.arna.jcraft.JCraft;
import net.arna.jcraft.api.registry.JStandTypeRegistry;
import net.arna.jcraft.client.JClientConfig;
import net.arna.jcraft.client.renderer.entity.StandEntityModelRenderer;
import net.arna.jcraft.client.renderer.entity.layer.OriginGlowLayer;
import net.arna.jcraft.client.util.JAzRenderAccess;
import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.arna.jcraft.common.stand.OriginSkillCatalog;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * The {@link StandEntityRenderer} for {@link OriginEntity}.
 */
@Environment(EnvType.CLIENT)
public class OriginRenderer extends StandEntityRenderer<OriginEntity> {
    public static final float BARRAGE_PHANTOM_ARM_ALPHA = 0.58f;
    public static final float FIRST_PERSON_BARRAGE_ARM_ALPHA = 0.70f;
    private static final String[] PHANTOM_BARRAGE_BONES = {
            "barrage_right_arm", "barrage_right_arm2", "barrage_right_arm3",
            "barrage_left_arm", "barrage_left_arm2", "barrage_left_arm3"
    };
    private static final String[] FIRST_PERSON_LEFT_BARRAGE_BONES = {
            "barrage_left_arm", "barrage_left_arm2", "barrage_left_arm3"
    };
    private static final String[] FIRST_PERSON_RIGHT_BARRAGE_BONES = {
            "barrage_right_arm", "barrage_right_arm2", "barrage_right_arm3"
    };
    private static final Set<String> FIRST_PERSON_BARRAGE_HIDDEN_BONES = Set.of(
            "torso", "body", "upperBody", "chest_core", "back_core", "head", "crown_halo",
            "void_ring_outer", "void_ring_inner",
            "wing_left_upper", "wing_left_mid", "wing_left_lower",
            "wing_right_upper", "wing_right_mid", "wing_right_lower",
            "cloak_back", "cloak_back_lower", "cloak_left", "cloak_right",
            "pauldron_left", "pauldron_right",
            "legLeft", "lower_legLeft", "legRight", "lower_legRight"
    );
    private static final Set<String> FIRST_PERSON_COMBAT_HIDDEN_RINGS = Set.of(
            "void_ring_outer", "void_ring_inner"
    );
    private static final Set<String> PILOT_SQUEEZED_HIDDEN_BONES = Set.of(
            "crown_halo", "void_ring_outer", "void_ring_inner",
            "wing_left_upper", "wing_left_mid", "wing_left_lower",
            "wing_right_upper", "wing_right_mid", "wing_right_lower",
            "cloak_back", "cloak_back_lower", "cloak_left", "cloak_right",
            "back_core"
    );
    private static final double PILOT_SQUEEZE_START_DIST = 2.8;
    private static final double PILOT_SQUEEZE_HIDE_DIST = 0.65;

    public OriginRenderer(final @NonNull EntityRendererProvider.Context context) {
        super(context, b -> b
                        .setAnimatorProvider(OriginAnimator::new)
                        .setModelRenderer(OriginModelRenderer::new)
                        .setPrerenderEntry(originPreRenderEntry())
                        .addRenderLayer(new StandEntityRenderer.StandHandItemsRenderLayer<>())
                        .addRenderLayer(new OriginGlowLayer()),
                JStandTypeRegistry.ORIGIN.get(), 0f, 0f);
    }

    public static boolean isLocalFirstPerson(final @NonNull OriginEntity origin) {
        return !origin.isUiPreview() && StandEntityRenderer.shouldApplyAlpha(origin);
    }

    public static boolean isLocalFirstPersonBarrage(final @NonNull OriginEntity origin) {
        return isLocalFirstPerson(origin)
                && origin.getState() == OriginEntity.State.BARRAGE
                && origin.getMoveStun() > 0;
    }

    /**
     * Returns true when Origin is performing a non-barrage attack (Heavy, Specials, Grab, Ult, etc.) in first person.
     */
    public static boolean isLocalFirstPersonAttack(final @NonNull OriginEntity origin) {
        return isLocalFirstPerson(origin)
                && origin.getMoveStun() > 0
                && origin.getState() != OriginEntity.State.IDLE
                && origin.getState() != OriginEntity.State.BLOCK
                && origin.getState() != OriginEntity.State.BARRAGE;
    }

    public static boolean isLocalPilotCamera(final @NonNull OriginEntity origin) {
        if (origin.isUiPreview() || !origin.isRemoteAndControllable()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.getCameraEntity() == origin;
    }

    public static double getPilotCameraDistance(final @NonNull OriginEntity origin, final float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 camPos = mc.gameRenderer.mainCamera().position();
        Vec3 eyePos = origin.getEyePosition(partialTick);
        return camPos.distanceTo(eyePos);
    }

    public static boolean isPilotCameraSqueezed(final @NonNull OriginEntity origin, final float partialTick) {
        if (!isLocalPilotCamera(origin)) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.options.getCameraType().isFirstPerson()
                || getPilotCameraDistance(origin, partialTick) < PILOT_SQUEEZE_START_DIST;
    }

    public static float getPilotProximityAlpha(final @NonNull OriginEntity origin, final float partialTick) {
        if (!isLocalPilotCamera(origin)) {
            return 1.0f;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson()) {
            return 0.0f;
        }
        double dist = getPilotCameraDistance(origin, partialTick);
        if (dist <= PILOT_SQUEEZE_HIDE_DIST) {
            return 0.0f;
        }
        if (dist < PILOT_SQUEEZE_START_DIST) {
            float t = (float) ((dist - PILOT_SQUEEZE_HIDE_DIST) / (PILOT_SQUEEZE_START_DIST - PILOT_SQUEEZE_HIDE_DIST));
            return Mth.clamp(0.16f + t * 0.66f, 0.16f, 0.82f);
        }
        return 1.0f;
    }

    /**
     * Computes Origin's effective render alpha, enforcing first-person combat/barrage
     * translucency matching Star Platinum and other Stands even for borrowed long-reach moves.
     */
    public static float getEffectiveAlpha(final @NonNull OriginEntity origin, final float partialTick) {
        if (origin.isUiPreview()) {
            return 1.0f;
        }
        if (isLocalPilotCamera(origin)) {
            return getPilotProximityAlpha(origin, partialTick);
        }
        final float base = StandEntityRenderer.getAlpha(origin, partialTick);
        if (!StandEntityRenderer.shouldApplyAlpha(origin) || origin.hasAlphaOverride()) {
            return base;
        }
        final JClientConfig config = JClientConfig.getInstance();
        if (!config.isDynamicFirstPersonStandOpacity()) {
            return base;
        }
        final float mult = config.getFirstPersonStandOpacityMult();
        if (origin.getMoveStun() > 0) {
            if (origin.getState() == OriginEntity.State.BARRAGE) {
                return Mth.clamp(0.78f * mult, 0.05f, 0.90f);
            }
            return Mth.clamp(0.80f * mult, 0.08f, 0.90f);
        }
        if (origin.isBlocking()) {
            return Math.min(base, 0.55f * mult);
        }
        return base;
    }

    private static Function<AzRendererPipelineContext<UUID, OriginEntity>, AzRendererPipelineContext<UUID, OriginEntity>> originPreRenderEntry() {
        final Function<AzRendererPipelineContext<UUID, OriginEntity>, AzRendererPipelineContext<UUID, OriginEntity>> basePre =
                StandEntityRenderer.preRenderEntry();
        return pc -> {
            final AzRendererPipelineContext<UUID, OriginEntity> out = basePre.apply(pc);
            final OriginEntity origin = out.animatable();
            final float targetAlpha = getEffectiveAlpha(origin, out.partialTick());
            if (isLocalPilotCamera(origin)) {
                JAzRenderAccess.setAlpha(out, targetAlpha <= 0.02f ? 0.0f : targetAlpha);
            } else if (origin.tickCount > 0 && (isLocalFirstPersonBarrage(origin) || isLocalFirstPersonAttack(origin))) {
                JAzRenderAccess.setAlpha(out, Math.max(0.02f, targetAlpha));
            } else if (targetAlpha < JAzRenderAccess.getAlpha(out)) {
                JAzRenderAccess.setAlpha(out, Math.max(0.02f, targetAlpha));
            }
            return out;
        };
    }

    @Override
    public int getBlockLightLevel(final @NonNull OriginEntity entity, final @NonNull BlockPos pos) {
        return entity.isUiPreview() ? 15 : super.getBlockLightLevel(entity, pos);
    }

    public static class OriginAnimator extends StandAnimator<OriginEntity> {
        public OriginAnimator() {
            super(JStandTypeRegistry.ORIGIN.get().getId().withPath(ANIMATION_STR_TEMPLATE::formatted),
                    false, false, 0f, 0f, 90f);
        }

        @Override
        public @Nullable AzBakedAnimation getAnimation(final @Nullable OriginEntity animatable, final String name) {
            final OriginSkillCatalog.BorrowedAnimSpec spec = OriginSkillCatalog.BorrowedAnimSpec.parse(name);
            if (spec != null) {
                final AzBakedAnimations baked = AzBakedAnimationCache.getInstance()
                        .getNullable(JCraft.id(ANIMATION_STR_TEMPLATE.formatted(spec.standPath())));
                if (baked != null) {
                    final AzBakedAnimation clip = baked.getAnimation(spec.clipName());
                    if (clip != null) {
                        return clip;
                    }
                }
                final String fallbackClip = animatable != null ? animatable.getState().getNativeClipName() : "idle";
                return super.getAnimation(animatable, fallbackClip);
            }
            return super.getAnimation(animatable, name);
        }

        @Override
        public void setCustomAnimations(final @NonNull OriginEntity animatable, final float partialTicks) {
            super.setCustomAnimations(animatable, partialTicks);
            if (isLocalFirstPersonBarrage(animatable)) {
                final var model = context().boneCache().getBakedModel();
                final AzBone leftArm = model.getBoneOrNull("armLeft");
                if (leftArm != null) {
                    leftArm.setPosX(Math.max(4.5f, leftArm.getPosX() + 4.5f));
                    leftArm.setPosY(leftArm.getPosY() - 1.5f);
                }
                final AzBone rightArm = model.getBoneOrNull("armRight");
                if (rightArm != null) {
                    rightArm.setPosX(Math.min(-4.5f, rightArm.getPosX() - 4.5f));
                    rightArm.setPosY(rightArm.getPosY() - 1.5f);
                }
                for (final String name : FIRST_PERSON_LEFT_BARRAGE_BONES) {
                    final AzBone arm = model.getBoneOrNull(name);
                    if (arm != null) {
                        arm.setPosX(Math.max(3.5f, arm.getPosX() + 3.5f));
                        arm.setPosY(arm.getPosY() - 1.5f);
                    }
                }
                for (final String name : FIRST_PERSON_RIGHT_BARRAGE_BONES) {
                    final AzBone arm = model.getBoneOrNull(name);
                    if (arm != null) {
                        arm.setPosX(Math.min(-3.5f, arm.getPosX() - 3.5f));
                        arm.setPosY(arm.getPosY() - 1.5f);
                    }
                }
                return;
            }
            if (!animatable.isPlayingBorrowedAnim()) {
                return;
            }
            final var model = context().boneCache().getBakedModel();
            for (final String armName : PHANTOM_BARRAGE_BONES) {
                final AzBone arm = model.getBoneOrNull(armName);
                if (arm != null) {
                    arm.setScaleX(0.0f);
                    arm.setScaleY(0.0f);
                    arm.setScaleZ(0.0f);
                }
            }

            final float t = animatable.tickCount + partialTicks;
            final float combatBoost = animatable.getMoveStun() > 0 ? 1.0f : 0.35f;

            final AzBone outerRing = model.getBoneOrNull("void_ring_outer");
            if (outerRing != null) {
                outerRing.setRotZ(t * (0.14f + 0.16f * combatBoost));
                outerRing.setRotX(0.08f * Mth.sin(t * 0.22f));
            }
            final AzBone innerRing = model.getBoneOrNull("void_ring_inner");
            if (innerRing != null) {
                innerRing.setRotZ(-t * (0.20f + 0.22f * combatBoost));
                innerRing.setRotY(0.10f * Mth.cos(t * 0.26f));
            }

            animateWingPair(model.getBoneOrNull("wing_left_upper"), model.getBoneOrNull("wing_right_upper"), t, combatBoost, 0.26f, 0.0f);
            animateWingPair(model.getBoneOrNull("wing_left_mid"), model.getBoneOrNull("wing_right_mid"), t, combatBoost, 0.20f, 0.7f);
            animateWingPair(model.getBoneOrNull("wing_left_lower"), model.getBoneOrNull("wing_right_lower"), t, combatBoost, 0.14f, 1.4f);

            final AzBone cloakBack = model.getBoneOrNull("cloak_back");
            if (cloakBack != null) {
                cloakBack.setRotX((0.18f + 0.12f * combatBoost) + 0.09f * Mth.sin(t * 0.34f));
            }
            final AzBone cloakBackLower = model.getBoneOrNull("cloak_back_lower");
            if (cloakBackLower != null) {
                cloakBackLower.setRotX((0.12f + 0.10f * combatBoost) + 0.12f * Mth.cos(t * 0.38f));
            }
            final AzBone cloakLeft = model.getBoneOrNull("cloak_left");
            if (cloakLeft != null) {
                cloakLeft.setRotZ(0.10f + 0.08f * Mth.sin(t * 0.32f));
            }
            final AzBone cloakRight = model.getBoneOrNull("cloak_right");
            if (cloakRight != null) {
                cloakRight.setRotZ(-(0.10f + 0.08f * Mth.sin(t * 0.32f)));
            }

            final AzBone crownHalo = model.getBoneOrNull("crown_halo");
            if (crownHalo != null) {
                crownHalo.setPosY(0.35f * Mth.sin(t * 0.28f));
                crownHalo.setRotY(t * 0.06f);
            }

            final AzBone pauldronLeft = model.getBoneOrNull("pauldron_left");
            if (pauldronLeft != null) {
                pauldronLeft.setRotZ(0.08f * combatBoost + 0.04f * Mth.sin(t * 0.3f));
            }
            final AzBone pauldronRight = model.getBoneOrNull("pauldron_right");
            if (pauldronRight != null) {
                pauldronRight.setRotZ(-(0.08f * combatBoost + 0.04f * Mth.sin(t * 0.3f)));
            }

            final float corePulse = 1.0f + 0.06f * Mth.sin(t * 0.45f);
            final AzBone chestCore = model.getBoneOrNull("chest_core");
            if (chestCore != null) {
                chestCore.setScaleX(corePulse);
                chestCore.setScaleY(corePulse);
                chestCore.setScaleZ(corePulse);
            }
            final AzBone backCore = model.getBoneOrNull("back_core");
            if (backCore != null) {
                backCore.setScaleX(corePulse);
                backCore.setScaleY(corePulse);
                backCore.setScaleZ(corePulse);
            }
        }

        private static void animateWingPair(
                final @Nullable AzBone left,
                final @Nullable AzBone right,
                final float t,
                final float combatBoost,
                final float baseFlare,
                final float phase) {
            final float flap = 0.07f * Mth.sin(t * 0.36f + phase);
            final float yRot = baseFlare + 0.14f * combatBoost + flap;
            final float zRot = 0.06f * combatBoost + 0.04f * Mth.cos(t * 0.36f + phase);
            if (left != null) {
                left.setRotY(-yRot);
                left.setRotZ(zRot);
            }
            if (right != null) {
                right.setRotY(yRot);
                right.setRotZ(-zRot);
            }
        }
    }

    private static final class OriginModelRenderer extends StandEntityModelRenderer<OriginEntity> {
        private @Nullable AzRendererPipelineContext<UUID, OriginEntity> activeContext;

        private OriginModelRenderer(
                final @NonNull AzRendererPipeline<UUID, OriginEntity> pipeline,
                final @NonNull AzLayerRenderer<UUID, OriginEntity> layerRenderer) {
            super(pipeline, layerRenderer);
        }

        @Override
        public void renderRecursively(
                final @NonNull AzRendererPipelineContext<UUID, OriginEntity> pc,
                final @NonNull AzBone bone,
                final boolean isReRender) {
            final AzRendererPipelineContext<UUID, OriginEntity> prevContext = this.activeContext;
            this.activeContext = pc;
            final OriginEntity origin = pc.animatable();
            final boolean isPhantomArm = bone.getName().startsWith("barrage_");
            final int prevColor = pc.renderColor();
            if (isPhantomArm) {
                final float armAlpha = isLocalFirstPersonBarrage(origin)
                        ? FIRST_PERSON_BARRAGE_ARM_ALPHA
                        : BARRAGE_PHANTOM_ARM_ALPHA;
                JAzRenderAccess.setAlpha(pc, JAzRenderAccess.getAlpha(pc) * armAlpha);
            }
            try {
                super.renderRecursively(pc, bone, isReRender);
            } finally {
                if (isPhantomArm) {
                    pc.setRenderColor(prevColor);
                }
                this.activeContext = prevContext;
            }
        }

        @Override
        public boolean boneRenderOverride(
                final PoseStack poseStack,
                final AzBone bone,
                final AzBufferSource bufferSource,
                final VertexConsumer buffer,
                final float partialTick,
                final int packedLight,
                final int packedOverlay,
                final int color) {
            final AzRendererPipelineContext<UUID, OriginEntity> pc = this.activeContext;
            if (pc != null) {
                final OriginEntity origin = pc.animatable();
                final String boneName = bone.getName();
                if ((isLocalFirstPersonBarrage(origin) || isLocalFirstPersonAttack(origin))
                        && FIRST_PERSON_BARRAGE_HIDDEN_BONES.contains(boneName)) {
                    return true;
                }
                if (isLocalPilotCamera(origin)) {
                    final double dist = getPilotCameraDistance(origin, partialTick);
                    if ((Minecraft.getInstance().options.getCameraType().isFirstPerson() || dist < 1.35)
                            && FIRST_PERSON_BARRAGE_HIDDEN_BONES.contains(boneName)) {
                        return true;
                    }
                    if (dist < 2.65 && PILOT_SQUEEZED_HIDDEN_BONES.contains(boneName)) {
                        return true;
                    }
                }
                if (isLocalFirstPerson(origin)
                        && (origin.getMoveStun() > 0 || origin.isBlocking())
                        && FIRST_PERSON_COMBAT_HIDDEN_RINGS.contains(boneName)) {
                    return true;
                }
            }
            return super.boneRenderOverride(poseStack, bone, bufferSource, buffer, partialTick, packedLight, packedOverlay, color);
        }
    }
}
