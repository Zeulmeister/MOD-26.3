package net.arna.jcraft.client.rendering.handler;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.arna.jcraft.common.util.JUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

import java.util.Set;

/**
 * Dynamic UBO writer for JCraft's Minecraft 26.3 RenderPearl {@link net.minecraft.client.renderer.PostPass} effects.
 * Keeps UBO block layouts in lockstep with {@code post_effect/*.json} and {@code shaders/post/*.fsh}.
 */
public final class JPostEffectUniforms {
    public static final String ZA_WARUDO_CONFIG = "ZaWarudoConfig";
    public static final String TIME_ERASE_CONFIG = "TimeEraseConfig";
    public static final String COLOR_SHIFT_CONFIG = "ColorShiftConfig";
    public static final String BTD_CONFIG = "BtdConfig";

    private static final Set<String> DYNAMIC_BLOCKS = Set.of(
            ZA_WARUDO_CONFIG,
            TIME_ERASE_CONFIG,
            COLOR_SHIFT_CONFIG,
            BTD_CONFIG
    );

    private JPostEffectUniforms() {
    }

    public static boolean isDynamicBlock(String blockName) {
        return DYNAMIC_BLOCKS.contains(blockName);
    }

    public static int computeBlockSize(String blockName) {
        Std140SizeCalculator calc = new Std140SizeCalculator();
        switch (blockName) {
            case ZA_WARUDO_CONFIG -> calc
                    .putFloat() // DesaturateAmount
                    .putFloat() // ChromaticShift
                    .putFloat() // VignetteStrength
                    .putFloat() // Radius
                    .putFloat() // Time
                    .putVec3(); // TintColor
            case TIME_ERASE_CONFIG -> calc
                    .putFloat() // CrimsonIntensity
                    .putFloat() // ScanlineStrength
                    .putFloat() // Radius
                    .putFloat() // Time
                    .putVec3(); // TintColor
            case COLOR_SHIFT_CONFIG -> calc
                    .putFloat() // ShiftIntensity
                    .putFloat() // Time
                    .putFloat() // Radius
                    .putVec3(); // TintColor
            case BTD_CONFIG -> calc
                    .putFloat() // RewindTint
                    .putFloat() // Radius
                    .putFloat() // Time
                    .putVec3(); // TintColor
            default -> throw new IllegalArgumentException("Unknown dynamic post-effect UBO block: " + blockName);
        }
        return calc.align(16).get();
    }

    public static void writeDynamicBlock(String blockName, Std140Builder builder) {
        Minecraft client = Minecraft.getInstance();
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        float playerTime = client.player != null ? (client.player.tickCount + partialTick) * 0.05f : 0f;

        float[] originRgb = resolveOriginChromaRgb(client);

        switch (blockName) {
            case ZA_WARUDO_CONFIG -> {
                ZaWarudoShaderHandler zw = ZaWarudoShaderHandler.INSTANCE;
                float radius = Mth.lerp(partialTick, zw.prevRadius, zw.radius);
                float time = zw.ticks > 0 ? (zw.ticks + partialTick) * 0.05f : playerTime;
                float r = originRgb != null ? originRgb[0] : 0.88f;
                float g = originRgb != null ? originRgb[1] : 0.91f;
                float b = originRgb != null ? originRgb[2] : 1.06f;
                builder.putFloat(0.88f)
                        .putFloat(0.0045f)
                        .putFloat(0.65f)
                        .putFloat(radius)
                        .putFloat(time)
                        .putVec3(r, g, b);
            }
            case TIME_ERASE_CONFIG -> {
                CrimsonShaderHandler cr = CrimsonShaderHandler.INSTANCE;
                float radius = Mth.lerp(partialTick, cr.prevRadius, cr.radius);
                float time = cr.ticks > 0 ? (cr.ticks + partialTick) * 0.05f : playerTime;
                float r = originRgb != null ? originRgb[0] * 1.15f : 1.25f;
                float g = originRgb != null ? originRgb[1] * 0.45f : 0.22f;
                float b = originRgb != null ? originRgb[2] * 0.65f : 0.34f;
                builder.putFloat(0.72f)
                        .putFloat(0.12f)
                        .putFloat(radius)
                        .putFloat(time)
                        .putVec3(r, g, b);
            }
            case COLOR_SHIFT_CONFIG -> {
                ColorShiftShaderHandler cs = ColorShiftShaderHandler.INSTANCE;
                float shift = cs.renderingEffect ? cs.getIntensity() : 0.58f;
                float focusFade = RangerFocusShaderHandler.INSTANCE.getFade();
                float r = originRgb != null ? originRgb[0] : (0.95f + 0.10f * Mth.sin(playerTime * 1.3f));
                float g = originRgb != null ? originRgb[1] : (0.95f + 0.10f * Mth.sin(playerTime * 1.7f + 2.1f));
                float b = originRgb != null ? originRgb[2] : (0.95f + 0.10f * Mth.sin(playerTime * 1.1f + 4.2f));
                builder.putFloat(shift)
                        .putFloat(playerTime)
                        .putFloat(focusFade)
                        .putVec3(r, g, b);
            }
            case BTD_CONFIG -> {
                MandomRewindShaderHandler mr = MandomRewindShaderHandler.INSTANCE;
                float progress = mr.duration > 0
                        ? Mth.clamp((mr.ticks + partialTick) / (float) mr.duration, 0f, 1f)
                        : 0f;
                float rewindTint = mr.renderingEffect ? Mth.sin(progress * Mth.PI) * 0.72f : 0.65f;
                float radius = mr.renderingEffect ? (1.0f - progress) * 1.4f : 0.0f;
                float time = mr.ticks > 0 ? (mr.ticks + partialTick) * 0.05f : playerTime;
                float r = originRgb != null ? originRgb[0] * 0.55f : 0.32f;
                float g = originRgb != null ? originRgb[1] * 0.28f : 0.10f;
                float b = originRgb != null ? originRgb[2] * 0.85f : 0.45f;
                builder.putFloat(rewindTint)
                        .putFloat(radius)
                        .putFloat(time)
                        .putVec3(r, g, b);
            }
            default -> {
            }
        }
    }

    private static float[] resolveOriginChromaRgb(Minecraft client) {
        if (client.player == null) {
            return null;
        }
        if (JUtils.getStand(client.player) instanceof OriginEntity origin) {
            int packed = origin.getCustomGlowRgb();
            if (packed >= 0) {
                float r = ((packed >> 16) & 0xFF) / 255.0f;
                float g = ((packed >> 8) & 0xFF) / 255.0f;
                float b = (packed & 0xFF) / 255.0f;
                return new float[]{r, g, b};
            }
        }
        return null;
    }
}
