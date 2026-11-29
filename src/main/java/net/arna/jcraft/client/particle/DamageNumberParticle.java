package net.arna.jcraft.client.particle;

import com.mojang.blaze3d.vertex.PoseStack;
import net.arna.jcraft.client.JClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

public class DamageNumberParticle extends Particle {
    public static final ParticleRenderType RENDER_TYPE =
            new ParticleRenderType("jcraft:damage_number", "jcraft_damage_number");
    private static final List<Float> POSITIONS = List.of(0f, -0.25f, 0.12f, -0.12f, 0.25f);
    private static final DecimalFormat DF = new DecimalFormat("0.0");

    private final Component text;
    private final int color;

    public DamageNumberParticle(ClientLevel clientLevel, double x, double y, double z,
                                double damageAmount, double ySpeed, double animationPos) {
        super(clientLevel, x, y, z);
        this.lifetime = 35;
        this.gravity = 0.0f;
        this.hasPhysics = false;
        this.color = JClientConfig.getInstance().getDummyDamageIndicatorColor();
        this.text = Component.literal(DF.format(Math.abs(damageAmount)));
        this.yd = 0.14;
        int posIndex = Math.floorMod((int) animationPos, POSITIONS.size());
        this.xd = POSITIONS.get(posIndex) * 0.12;
        this.zd = 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        this.xd *= 0.9;
        this.yd *= 0.88;
    }

    @Override
    public @NotNull ParticleRenderType getGroup() {
        return RENDER_TYPE;
    }

    public Component getText() {
        return text;
    }

    public int getColor() {
        return color;
    }

    private RenderEntry extractEntry(final float partialTick) {
        final double px = Mth.lerp(partialTick, this.xo, this.x);
        final double py = Mth.lerp(partialTick, this.yo, this.y);
        final double pz = Mth.lerp(partialTick, this.zo, this.z);
        final float progress = Mth.clamp((this.age + partialTick) / Math.max(1.0f, (float) this.lifetime), 0.0f, 1.0f);
        final float fade = progress < 0.65f ? 1.0f : Mth.clamp(1.0f - (progress - 0.65f) / 0.35f, 0.0f, 1.0f);
        final int alpha = Mth.clamp(Math.round(fade * 255.0f), 0, 255);
        final int argb = (alpha << 24) | (this.color & 0x00FFFFFF);
        final float popScale = progress < 0.15f ? Mth.lerp(progress / 0.15f, 0.032f, 0.025f) : 0.025f;
        return new RenderEntry(new Vec3(px, py, pz), this.text.getVisualOrderText(), argb, popScale);
    }

    public record RenderEntry(Vec3 worldPos, FormattedCharSequence text, int argb, float scale) {}

    public record RenderState(List<RenderEntry> entries) implements ParticleGroupRenderState {
        @Override
        public void submit(final SubmitNodeCollector collector, final CameraRenderState cameraState) {
            if (entries.isEmpty()) {
                return;
            }
            final Font font = Minecraft.getInstance().font;
            final PoseStack poseStack = new PoseStack();
            for (final RenderEntry entry : entries) {
                if (((entry.argb() >>> 24) & 0xFF) <= 4) {
                    continue;
                }
                final Vec3 rel = entry.worldPos().subtract(cameraState.pos);
                poseStack.pushPose();
                poseStack.translate(rel.x, rel.y, rel.z);
                poseStack.rotate(cameraState.orientation);
                poseStack.scale(entry.scale(), -entry.scale(), entry.scale());
                final float xOffset = -font.width(entry.text()) / 2.0f;
                collector.submitText(poseStack, xOffset, 0.0f, entry.text(), true,
                        Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, entry.argb(), 0, 0);
                poseStack.popPose();
            }
        }
    }

    public static class Group extends ParticleGroup<DamageNumberParticle> {
        public Group(final ParticleEngine engine) {
            super(engine);
        }

        @Override
        public @NotNull ParticleGroupRenderState extractRenderState(final Frustum frustum, final Camera camera, final float partialTick) {
            if (this.particles.isEmpty()) {
                return new RenderState(List.of());
            }
            final List<RenderEntry> entries = new ArrayList<>(this.particles.size());
            for (final DamageNumberParticle particle : this.particles) {
                if (particle != null && particle.isAlive()) {
                    entries.add(particle.extractEntry(partialTick));
                }
            }
            return new RenderState(entries);
        }
    }

    public static class Factory implements ParticleProvider<SimpleParticleType> {
        public Factory(SpriteSet spriteSet) {}

        @Override
        public Particle createParticle(@NotNull SimpleParticleType type, @NotNull ClientLevel level,
                                       double x, double y, double z,
                                       double xSpeed, double ySpeed, double zSpeed, @NotNull RandomSource random) {
            return new DamageNumberParticle(level, x, y, z, xSpeed, ySpeed, zSpeed);
        }
    }
}
