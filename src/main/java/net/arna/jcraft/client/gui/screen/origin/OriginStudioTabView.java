package net.arna.jcraft.client.gui.screen.origin;

import net.arna.jcraft.client.gui.screen.origin.OriginArsenalUi.ChromaBar;
import net.arna.jcraft.client.gui.screen.origin.OriginArsenalUi.PillRect;
import net.arna.jcraft.client.gui.screen.origin.OriginArsenalUi.StudioAnimSpec;
import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

/**
 * Tab 1 view for {@link net.arna.jcraft.client.gui.screen.OriginArsenalScreen}:
 * Live 3D rotating Origin preview + Chroma RGB Color Forge with GUI Scale 3–4 safe clamping.
 */
@Environment(EnvType.CLIENT)
public final class OriginStudioTabView {
    private static final int[] CHROMA_SWATCHES = {
            0xA828FF, // Void Violet
            0xFF223D, // Crimson Eclipse
            0x18DCFF, // Astral Cyan
            0xFFD228, // Solar Gold
            0x00FFAA, // Emerald Warp
            0xFFF8E6, // Celestial Ivory
            0xFF5CE1, // Neon Magenta
            0xDCE6FF  // Abyssal Silver
    };

    private static final List<StudioAnimSpec> STUDIO_ANIM_SPECS = List.of(
            new StudioAnimSpec(OriginEntity.State.BARRAGE, "jcraft.origin.studio.anim.barrage", 44),
            new StudioAnimSpec(OriginEntity.State.HEAVY, "jcraft.origin.studio.anim.heavy", 32),
            new StudioAnimSpec(OriginEntity.State.TIME_STOP, "jcraft.origin.studio.anim.timestop", 44),
            new StudioAnimSpec(OriginEntity.State.GRAB, "jcraft.origin.studio.anim.grab", 34)
    );

    private final List<PillRect> studioPills = new ArrayList<>();
    private final List<ChromaBar> chromaBars = new ArrayList<>();
    private int previewBoxX, previewBoxY, previewBoxW, previewBoxH;
    private int rightPaneX, rightPaneW;

    public void rebuildLayout(
            int listX, int listW, int contentTop, int contentBottom,
            IntConsumer onCycleSkin,
            Runnable onToggleAutoSpin,
            Runnable onPlaySummon,
            Runnable onToggleChroma,
            IntConsumer onApplySwatch,
            Runnable onResetChroma,
            BiConsumer<OriginEntity.State, Integer> onPlayAnim) {
        studioPills.clear();
        chromaBars.clear();

        int leftPaneW = Math.max(76, (int) (listW * 0.48f) - 4);
        this.rightPaneX = listX + leftPaneW + 8;
        this.rightPaneW = Math.max(74, (listX + listW) - this.rightPaneX);

        int availH = Math.max(84, contentBottom - contentTop);
        int controlsH = Math.min(44, Math.max(36, availH - 44));
        int ctrlRowH = (controlsH - 6) / 3;
        int ctrlPitch = ctrlRowH + 2;

        this.previewBoxX = listX;
        this.previewBoxY = contentTop;
        this.previewBoxW = leftPaneW;
        this.previewBoxH = Math.max(40, availH - controlsH - 3);

        int ctrlY1 = Math.min(contentBottom - ctrlPitch * 3, this.previewBoxY + this.previewBoxH + 3);
        int ctrlY2 = ctrlY1 + ctrlPitch;
        int ctrlY3 = ctrlY2 + ctrlPitch;

        int skinNavArrowW = Math.min(16, Math.max(12, leftPaneW / 6));
        int skinLabelW = Math.max(28, leftPaneW - skinNavArrowW * 2 - 4);
        studioPills.add(new PillRect(this.previewBoxX, ctrlY1, skinNavArrowW, ctrlRowH, () -> onCycleSkin.accept(-1)));
        studioPills.add(new PillRect(this.previewBoxX + skinNavArrowW + 2 + skinLabelW + 2, ctrlY1, skinNavArrowW, ctrlRowH,
                () -> onCycleSkin.accept(1)));

        int halfCtrlW = Math.max(24, (leftPaneW - 3) / 2);
        studioPills.add(new PillRect(this.previewBoxX, ctrlY2, halfCtrlW, ctrlRowH, onToggleAutoSpin));
        studioPills.add(new PillRect(this.previewBoxX + halfCtrlW + 3, ctrlY2, halfCtrlW, ctrlRowH, onPlaySummon));

        int toggleY = contentTop + 12;
        int toggleH = availH < 120 ? 12 : 14;
        studioPills.add(new PillRect(this.rightPaneX, toggleY, this.rightPaneW, toggleH, onToggleChroma));

        int sliderStartY = toggleY + toggleH + 4;
        int bottomAreaH = 38;
        int sliderPitch = Math.max(13, Math.min(24, (contentBottom - sliderStartY - bottomAreaH) / 3));
        int barH = sliderPitch >= 17 ? 10 : 8;
        int sliderW = Math.max(26, this.rightPaneW - 36);
        for (int ch = 0; ch < 3; ch++) {
            chromaBars.add(new ChromaBar(ch, this.rightPaneX + 13, sliderStartY + ch * sliderPitch, sliderW, barH));
        }

        int swatchY = Math.min(contentBottom - 29, sliderStartY + 3 * sliderPitch + 10);
        int swCount = CHROMA_SWATCHES.length;
        int swGap = 2;
        int swSize = Math.max(8, Math.min(18, (this.rightPaneW - swGap * (swCount - 1)) / swCount));
        for (int i = 0; i < swCount; i++) {
            final int swRgb = CHROMA_SWATCHES[i];
            int sx = this.rightPaneX + i * (swSize + swGap);
            studioPills.add(new PillRect(sx, swatchY, swSize, 12, () -> onApplySwatch.accept(swRgb)));
        }

        int resetY = Math.min(contentBottom - 13, swatchY + 15);
        studioPills.add(new PillRect(this.rightPaneX, resetY, this.rightPaneW, 12, onResetChroma));

        int animGap = 2;
        int animW = Math.max(16, (leftPaneW - animGap * (STUDIO_ANIM_SPECS.size() - 1)) / STUDIO_ANIM_SPECS.size());
        for (int i = 0; i < STUDIO_ANIM_SPECS.size(); i++) {
            final StudioAnimSpec spec = STUDIO_ANIM_SPECS.get(i);
            int ax = this.previewBoxX + i * (animW + animGap);
            studioPills.add(new PillRect(ax, ctrlY3, animW, ctrlRowH,
                    () -> onPlayAnim.accept(spec.state(), spec.durationTicks())));
        }
    }

    public boolean isInsidePreview(double mx, double my) {
        return mx >= previewBoxX && mx <= previewBoxX + previewBoxW
                && my >= previewBoxY && my <= previewBoxY + previewBoxH;
    }

    public int hitTestChromaBar(double mx, double my) {
        for (ChromaBar bar : chromaBars) {
            if (bar.contains(mx, my)) {
                return bar.channel();
            }
        }
        return -1;
    }

    public @Nullable ChromaBar getChromaBar(int channel) {
        return (channel >= 0 && channel < chromaBars.size()) ? chromaBars.get(channel) : null;
    }

    public boolean handlePillClick(double mx, double my) {
        for (PillRect pill : studioPills) {
            if (pill.contains(mx, my)) {
                pill.action().run();
                return true;
            }
        }
        return false;
    }

    public boolean render(
            GuiGraphicsExtractor gui, Font font, int mouseX, int mouseY, float partialTick,
            int contentTop, @Nullable OriginEntity previewOrigin, int currentSkin, String skinLabel,
            float previewYawDeg, float previewPitchDeg, boolean autoSpin,
            OriginEntity.State previewAnimState, int previewAnimTicks,
            boolean chromaEnabled, int chromaR, int chromaG, int chromaB, int packedRgb) {
        boolean renderedPreview = false;
        int glowAccent = chromaEnabled ? (0xFF000000 | packedRgb) : 0xFFC084FC;
        gui.fill(previewBoxX, previewBoxY, previewBoxX + previewBoxW, previewBoxY + previewBoxH, 0xDD070510);
        gui.outline(previewBoxX, previewBoxY, previewBoxW, previewBoxH, glowAccent);
        int pedY = previewBoxY + previewBoxH - 10;
        gui.fill(previewBoxX + 12, pedY, previewBoxX + previewBoxW - 12, pedY + 2, (glowAccent & 0x00FFFFFF) | 0x66000000);

        if (previewOrigin != null) {
            previewOrigin.setSkin(currentSkin);
            previewOrigin.setCustomGlowRgb(chromaEnabled ? packedRgb : -1);
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                previewOrigin.setPos(player.getX(), player.getY() + 1.0, player.getZ());
            }
            previewOrigin.yBodyRot = 180.0f;
            previewOrigin.yBodyRotO = 180.0f;
            previewOrigin.setYRot(180.0f);
            previewOrigin.yRotO = 180.0f;
            previewOrigin.yHeadRot = 180.0f;
            previewOrigin.yHeadRotO = 180.0f;
            previewOrigin.setXRot(0.0f);
            previewOrigin.xRotO = 0.0f;

            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            EntityRenderState state = dispatcher.extractEntity(previewOrigin, partialTick);
            state.shadowPieces.clear();
            state.outlineColor = 0;

            float scale = Mth.clamp(Math.min(previewBoxW * 0.25f, previewBoxH * 0.28f), 20.0f, 50.0f);
            Vector3f translation = new Vector3f(0.0f, previewOrigin.getBbHeight() * 0.56f + 0.14f, 0.0f);
            Quaternionf rot = new Quaternionf()
                    .rotateZ((float) Math.PI)
                    .rotateX((float) Math.toRadians(previewPitchDeg))
                    .rotateY((float) Math.toRadians(previewYawDeg));
            Quaternionf camAngle = new Quaternionf().rotateX((float) Math.toRadians(previewPitchDeg));
            gui.entity(state, scale, translation, rot, camAngle,
                    previewBoxX + 2, previewBoxY + 2,
                    previewBoxX + previewBoxW - 2, previewBoxY + previewBoxH - 2);
            renderedPreview = true;
        }

        OriginArsenalUi.drawScaledCenteredText(gui, font,
                Component.translatable("jcraft.origin.studio.drag_hint").getString(),
                previewBoxX + previewBoxW / 2.0f, previewBoxY + 4, 0.68f, previewBoxW - 8, 0xCCDDD6FE);

        if (studioPills.size() >= 4) {
            PillRect prevBtn = studioPills.get(0);
            PillRect nextBtn = studioPills.get(1);
            OriginArsenalUi.drawPillButton(gui, font, prevBtn, "◀", mouseX, mouseY, 0xEE2B1648, 0xFFA855F7, 0xFFF3E8FF);
            OriginArsenalUi.drawPillButton(gui, font, nextBtn, "▶", mouseX, mouseY, 0xEE2B1648, 0xFFA855F7, 0xFFF3E8FF);
            int labelX = prevBtn.x() + prevBtn.w() + 2;
            int labelW = Math.max(16, nextBtn.x() - labelX - 2);
            gui.fill(labelX, prevBtn.y(), labelX + labelW, prevBtn.y() + prevBtn.h(), 0xBB140D24);
            gui.outline(labelX, prevBtn.y(), labelW, prevBtn.h(), 0x777C3AED);
            OriginArsenalUi.drawScaledCenteredText(gui, font, skinLabel,
                    labelX + labelW / 2.0f, prevBtn.y() + (prevBtn.h() - 5) * 0.5f, 0.70f, labelW - 4, 0xFFFDE68A);

            PillRect spinBtn = studioPills.get(2);
            PillRect summonBtn = studioPills.get(3);
            String spinText = (autoSpin ? "⟳ " : "⏸ ") + Component.translatable("jcraft.origin.studio.spin").getString();
            OriginArsenalUi.drawPillButton(gui, font, spinBtn, spinText, mouseX, mouseY,
                    autoSpin ? 0xEE3B0764 : 0xBB18102C, autoSpin ? 0xFFE879F9 : 0x667C3AED,
                    autoSpin ? 0xFFFDE68A : 0xFFC4B5FD);
            OriginArsenalUi.drawPillButton(gui, font, summonBtn,
                    "✦ " + Component.translatable("jcraft.origin.studio.summon").getString(),
                    mouseX, mouseY, 0xEE271546, 0xFFC084FC, 0xFFE9D5FF);
        }

        int animStartIdx = studioPills.size() - STUDIO_ANIM_SPECS.size();
        for (int i = 0; i < STUDIO_ANIM_SPECS.size() && animStartIdx + i < studioPills.size(); i++) {
            StudioAnimSpec spec = STUDIO_ANIM_SPECS.get(i);
            PillRect animBtn = studioPills.get(animStartIdx + i);
            boolean activeAnim = previewAnimTicks > 0 && previewAnimState == spec.state();
            OriginArsenalUi.drawPillButton(gui, font, animBtn,
                    Component.translatable(spec.labelKey()).getString(),
                    mouseX, mouseY,
                    activeAnim ? 0xEE4C1D95 : 0xBB160E28,
                    activeAnim ? 0xFFF0ABFC : 0x889333EA,
                    activeAnim ? 0xFFFDE68A : 0xFFD8B4FE);
        }

        var pPose = gui.pose();
        pPose.pushMatrix();
        pPose.translate(rightPaneX, contentTop + 1);
        pPose.scale(0.82f, 0.82f);
        gui.text(font, OriginArsenalUi.fitText(font, Component.translatable("jcraft.origin.chroma.title").getString(),
                (int) (rightPaneW / 0.82f)), 0, 0, 0xFFE9D5FF, false);
        pPose.popMatrix();

        if (studioPills.size() >= 5) {
            PillRect togglePill = studioPills.get(4);
            int previewHex = chromaEnabled ? (0xFF000000 | packedRgb) : 0xFF4B5563;
            String toggleLabel = chromaEnabled
                    ? Component.translatable("jcraft.origin.chroma.enabled").getString()
                            + " #" + String.format(Locale.ROOT, "%06X", packedRgb)
                    : Component.translatable("jcraft.origin.chroma.disabled").getString();
            OriginArsenalUi.drawPillButton(gui, font, togglePill, toggleLabel, mouseX, mouseY,
                    chromaEnabled ? 0xEE18302A : 0xBB160E28,
                    chromaEnabled ? 0xFF34D399 : 0x889333EA,
                    chromaEnabled ? 0xFFA7F3D0 : 0xFFD8B4FE);
            gui.fill(togglePill.x() + 3, togglePill.y() + 3, togglePill.x() + 10, togglePill.y() + togglePill.h() - 3, previewHex);
            gui.outline(togglePill.x() + 3, togglePill.y() + 3, 7, Math.max(4, togglePill.h() - 6), 0xFFFFFFFF);
        }

        String[] chLabels = {"R", "G", "B"};
        int[] chVals = {chromaR, chromaG, chromaB};
        for (int i = 0; i < chromaBars.size(); i++) {
            ChromaBar bar = chromaBars.get(i);
            gui.text(font, chLabels[i], rightPaneX + 2, bar.y() + 1,
                    i == 0 ? 0xFFFCA5A5 : (i == 1 ? 0xFF6EE7B7 : 0xFF93C5FD), false);

            int segs = 16;
            for (int s = 0; s < segs; s++) {
                int sx0 = bar.x() + (s * bar.w()) / segs;
                int sx1 = bar.x() + ((s + 1) * bar.w()) / segs;
                int c = Math.round(255.0f * (s + 0.5f) / segs);
                int segColor = switch (i) {
                    case 0 -> 0xFF000000 | (c << 16) | ((chromaG / 3) << 8) | (chromaB / 3);
                    case 1 -> 0xFF000000 | ((chromaR / 3) << 16) | (c << 8) | (chromaB / 3);
                    default -> 0xFF000000 | ((chromaR / 3) << 16) | ((chromaG / 3) << 8) | c;
                };
                gui.fill(sx0, bar.y() + 1, sx1, bar.y() + bar.h() - 1, segColor);
            }
            gui.outline(bar.x(), bar.y(), bar.w(), bar.h(), 0xAA9333EA);

            int knobX = bar.x() + Math.round((chVals[i] / 255.0f) * Math.max(1, bar.w() - 4));
            gui.fill(knobX, bar.y() - 1, knobX + 4, bar.y() + bar.h() + 1, 0xFFFDE68A);
            gui.outline(knobX, bar.y() - 1, 4, bar.h() + 2, 0xFF1E1B4B);

            pPose.pushMatrix();
            pPose.translate(bar.x() + bar.w() + 4, bar.y() + 1.0f);
            pPose.scale(0.78f, 0.78f);
            gui.text(font, String.format(Locale.ROOT, "%3d", chVals[i]), 0, 0, 0xFFE9D5FF, false);
            pPose.popMatrix();
        }

        if (!chromaBars.isEmpty()) {
            ChromaBar lastBar = chromaBars.get(chromaBars.size() - 1);
            int swatchLabelY = lastBar.y() + lastBar.h() + 2;
            pPose.pushMatrix();
            pPose.translate(rightPaneX, swatchLabelY);
            pPose.scale(0.72f, 0.72f);
            gui.text(font, Component.translatable("jcraft.origin.chroma.swatches"), 0, 0, 0xFFC4B5FD, false);
            pPose.popMatrix();
        }

        for (int i = 0; i < CHROMA_SWATCHES.length; i++) {
            int pIdx = 5 + i;
            if (pIdx >= studioPills.size()) break;
            PillRect sw = studioPills.get(pIdx);
            int rgb = CHROMA_SWATCHES[i];
            boolean sel = chromaEnabled && packedRgb == rgb;
            boolean hov = sw.contains(mouseX, mouseY);
            gui.fill(sw.x(), sw.y(), sw.x() + sw.w(), sw.y() + sw.h(), 0xFF000000 | rgb);
            gui.outline(sw.x(), sw.y(), sw.w(), sw.h(), sel ? 0xFFFFFFFF : (hov ? 0xFFFDE68A : 0x883B0764));
        }

        int resetIdx = 5 + CHROMA_SWATCHES.length;
        if (resetIdx < studioPills.size()) {
            OriginArsenalUi.drawPillButton(gui, font, studioPills.get(resetIdx),
                    Component.translatable("jcraft.origin.chroma.reset").getString(),
                    mouseX, mouseY, 0xBB230D16, 0x88EF4444, 0xFFFCA5A5);
        }
        return renderedPreview;
    }
}
