package net.arna.jcraft.client.gui.screen.origin;

import net.arna.jcraft.api.component.living.CommonStandComponent;
import net.arna.jcraft.client.gui.screen.origin.OriginArsenalUi.PillRect;
import net.arna.jcraft.common.stand.OriginProfile;
import net.arna.jcraft.common.stand.OriginSynergy;
import net.arna.jcraft.platform.JComponentPlatformUtils;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * Tab 2 view for {@link net.arna.jcraft.client.gui.screen.OriginArsenalScreen}:
 * 4 saved player profiles, build code import/export, and scissored passive synergies list.
 */
@Environment(EnvType.CLIENT)
public final class OriginProfilesTabView {
    @FunctionalInterface
    public interface RenameHandler {
        void toggleRename(int slotIdx, int cardX, int cardY, int cardW);
    }

    private final List<PillRect> profilePills = new ArrayList<>();

    public void rebuildLayout(
            int listX, int listW, int contentTop, int contentBottom,
            RenameHandler onToggleRename,
            IntConsumer onLoadProfile,
            IntConsumer onSaveProfile,
            IntConsumer onClearProfile,
            Runnable onCopyBuildCode,
            Runnable onPasteBuildCode) {
        profilePills.clear();
        int cardsTop = contentTop + 12;
        int totalH = Math.max(96, contentBottom - cardsTop);
        int profilesSectionH = Math.max(54, Math.min(92, (int) (totalH * 0.43f)));
        int cardGap = 3;
        int cardW = Math.max(48, (listW - cardGap) / 2);
        int cardH = Math.max(25, (profilesSectionH - cardGap) / 2);
        for (int i = 0; i < OriginProfile.MAX_PROFILES; i++) {
            final int idx = i;
            int col = i % 2;
            int row = i / 2;
            int cx = listX + col * (cardW + cardGap);
            int cy = cardsTop + row * (cardH + cardGap);

            profilePills.add(new PillRect(cx + cardW - 14, cy + 2, 12, 9, () -> onToggleRename.toggleRename(idx, cx, cy, cardW)));

            int btnY = cy + cardH - 11;
            int clearW = 13;
            int halfActionW = Math.max(20, (cardW - clearW - 10) / 2);
            profilePills.add(new PillRect(cx + 3, btnY, halfActionW, 9, () -> onLoadProfile.accept(idx)));
            profilePills.add(new PillRect(cx + 3 + halfActionW + 2, btnY, halfActionW, 9, () -> onSaveProfile.accept(idx)));
            profilePills.add(new PillRect(cx + cardW - clearW - 3, btnY, clearW, 9, () -> onClearProfile.accept(idx)));
        }

        int codeBtnW = Math.min(62, Math.max(40, listW / 5));
        int pasteX = listX + listW - codeBtnW;
        int copyX = pasteX - codeBtnW - 3;
        profilePills.add(new PillRect(copyX, contentTop - 1, codeBtnW, 11, onCopyBuildCode));
        profilePills.add(new PillRect(pasteX, contentTop - 1, codeBtnW, 11, onPasteBuildCode));
    }

    public boolean handleClick(double mx, double my) {
        for (PillRect pill : profilePills) {
            if (pill.contains(mx, my)) {
                pill.action().run();
                return true;
            }
        }
        return false;
    }

    public void render(
            GuiGraphicsExtractor gui, Font font, int mouseX, int mouseY,
            int listX, int listW, int contentTop, int contentBottom,
            int editingProfileIdx, String[] profileDraftNames,
            IntFunction<String> skinLabelLookup, OriginSynergy.SynergySummary cachedSynergies) {
        var pPose = gui.pose();
        int codeBtnW = Math.min(62, Math.max(40, listW / 5));
        int titleMaxW = Math.max(40, listW - codeBtnW * 2 - 8);
        pPose.pushMatrix();
        pPose.translate(listX, contentTop);
        pPose.scale(0.76f, 0.76f);
        gui.text(font, OriginArsenalUi.fitText(font, Component.translatable("jcraft.origin.profiles.title").getString(),
                (int) (titleMaxW / 0.76f)), 0, 0, 0xFFE9D5FF, false);
        pPose.popMatrix();

        LocalPlayer player = Minecraft.getInstance().player;
        CommonStandComponent comp = player != null ? JComponentPlatformUtils.getStandComponent(player) : null;

        int cardsTop = contentTop + 12;
        int totalH = Math.max(96, contentBottom - cardsTop);
        int profilesSectionH = Math.max(54, Math.min(92, (int) (totalH * 0.43f)));
        int cardGap = 3;
        int cardW = Math.max(48, (listW - cardGap) / 2);
        int cardH = Math.max(25, (profilesSectionH - cardGap) / 2);

        for (int i = 0; i < OriginProfile.MAX_PROFILES; i++) {
            int col = i % 2;
            int row = i / 2;
            int cx = listX + col * (cardW + cardGap);
            int cy = cardsTop + row * (cardH + cardGap);
            OriginProfile saved = comp != null ? comp.getOriginProfile(i) : null;
            boolean hasData = saved != null;

            gui.fill(cx, cy, cx + cardW, cy + cardH, hasData ? 0xDD17112B : 0x99100B1C);
            gui.outline(cx, cy, cardW, cardH, hasData ? 0xFFA855F7 : 0x555B21B6);

            if (editingProfileIdx != i) {
                String headerTitle = (i + 1) + ". " + (hasData ? saved.name() : profileDraftNames[i]);
                pPose.pushMatrix();
                pPose.translate(cx + 4, cy + 2.0f);
                pPose.scale(0.74f, 0.74f);
                gui.text(font, OriginArsenalUi.fitText(font, headerTitle, (int) ((cardW - 22) / 0.74f)), 0, 0,
                        hasData ? 0xFFFDE68A : 0xFFA78BFA, false);
                pPose.popMatrix();
            }

            int subY = cy + (cardH >= 32 ? 12 : 9);
            if (hasData) {
                int dotColor = saved.customGlowRgb() >= 0 ? (0xFF000000 | saved.customGlowRgb()) : 0xFF9333EA;
                gui.fill(cx + 4, subY, cx + 9, subY + 5, dotColor);
                gui.outline(cx + 4, subY, 5, 5, 0xCCFFFFFF);
                String meta = skinLabelLookup.apply(saved.skin())
                        + (saved.customGlowRgb() >= 0 ? String.format(Locale.ROOT, " • #%06X", saved.customGlowRgb()) : "");
                pPose.pushMatrix();
                pPose.translate(cx + 12, subY);
                pPose.scale(0.66f, 0.66f);
                gui.text(font, OriginArsenalUi.fitText(font, meta, (int) ((cardW - 18) / 0.66f)), 0, 0, 0xFFD8B4FE, false);
                pPose.popMatrix();
            } else {
                pPose.pushMatrix();
                pPose.translate(cx + 4, subY);
                pPose.scale(0.66f, 0.66f);
                gui.text(font, OriginArsenalUi.fitText(font, Component.translatable("jcraft.origin.profile.empty").getString(),
                        (int) ((cardW - 10) / 0.66f)), 0, 0, 0xFF9CA3AF, false);
                pPose.popMatrix();
            }

            int pillBase = i * 4;
            if (pillBase + 3 < profilePills.size()) {
                boolean editingThis = (editingProfileIdx == i);
                OriginArsenalUi.drawPillButton(gui, font, profilePills.get(pillBase),
                        editingThis ? "✓" : "✎", mouseX, mouseY,
                        editingThis ? 0xEE183830 : 0xAA251342,
                        editingThis ? 0xFF34D399 : 0x889333EA,
                        editingThis ? 0xFFA7F3D0 : 0xFFD8B4FE);
                OriginArsenalUi.drawPillButton(gui, font, profilePills.get(pillBase + 1),
                        Component.translatable("jcraft.origin.profile.load").getString(),
                        mouseX, mouseY, hasData ? 0xEE183830 : 0x66161420,
                        hasData ? 0xFF34D399 : 0x444B5563, hasData ? 0xFFA7F3D0 : 0xFF6B7280);
                OriginArsenalUi.drawPillButton(gui, font, profilePills.get(pillBase + 2),
                        Component.translatable("jcraft.origin.profile.save").getString(),
                        mouseX, mouseY, 0xEE2B1648, 0xFFC084FC, 0xFFE9D5FF);
                OriginArsenalUi.drawPillButton(gui, font, profilePills.get(pillBase + 3), "✕",
                        mouseX, mouseY, hasData ? 0xCC3B1320 : 0x551A121C,
                        hasData ? 0xFFF87171 : 0x444B5563, hasData ? 0xFFFCA5A5 : 0xFF6B7280);
            }
        }

        int codeBase = OriginProfile.MAX_PROFILES * 4;
        if (codeBase + 1 < profilePills.size()) {
            OriginArsenalUi.drawPillButton(gui, font, profilePills.get(codeBase),
                    Component.translatable("jcraft.origin.profile.copy_code").getString(),
                    mouseX, mouseY, 0xEE23133D, 0xFFA855F7, 0xFFE9D5FF);
            OriginArsenalUi.drawPillButton(gui, font, profilePills.get(codeBase + 1),
                    Component.translatable("jcraft.origin.profile.paste_code").getString(),
                    mouseX, mouseY, 0xEE16302B, 0xFF34D399, 0xFFA7F3D0);
        }

        int actualCardsEnd = cardsTop + 2 * cardH + cardGap;
        int synHeaderY = actualCardsEnd + 3;
        pPose.pushMatrix();
        pPose.translate(listX, synHeaderY);
        pPose.scale(0.74f, 0.74f);
        gui.text(font, Component.translatable("jcraft.origin.synergies.title"), 0, 0, 0xFFE9D5FF, false);
        pPose.popMatrix();

        int synStartY = synHeaderY + 9;
        List<OriginSynergy.SynergyStatus> statuses = cachedSynergies.statuses();
        int availSynH = Math.max(45, contentBottom - synStartY);
        int synPitch = Math.max(9, Math.min(24, availSynH / Math.max(1, statuses.size())));
        int synH = Math.max(8, synPitch - 2);

        gui.enableScissor(listX - 1, synStartY, listX + listW + 1, contentBottom);
        for (int i = 0; i < statuses.size(); i++) {
            OriginSynergy.SynergyStatus st = statuses.get(i);
            int sy = synStartY + i * synPitch;
            if (sy >= contentBottom) {
                break;
            }
            boolean act = st.active();
            gui.fill(listX, sy, listX + listW, sy + synH, act ? 0xDD132B24 : 0x99120D22);
            gui.outline(listX, sy, listW, synH, act ? 0xFF34D399 : 0x556D28D9);

            String title = Component.translatable(st.type().getTitleKey()).getString();
            String desc = Component.translatable(st.type().getDescKey()).getString();
            String progress = act
                    ? Component.translatable("jcraft.origin.synergy.active").getString() + " (" + st.count() + "/" + st.required() + ")"
                    : (st.count() + "/" + st.required());

            float rowScale = synH >= 15 ? 0.74f : 0.66f;
            float rowTextY = synH >= 18 ? (sy + 2.5f) : (sy + Math.max(1.0f, (synH - 6.5f * rowScale) * 0.5f));

            int progW = Math.round(font.width(progress) * rowScale);
            pPose.pushMatrix();
            pPose.translate(listX + listW - progW - 4, rowTextY);
            pPose.scale(rowScale, rowScale);
            gui.text(font, progress, 0, 0, act ? 0xFF34D399 : 0xFFA78BFA, false);
            pPose.popMatrix();

            pPose.pushMatrix();
            pPose.translate(listX + 4, rowTextY);
            pPose.scale(rowScale, rowScale);
            gui.text(font, OriginArsenalUi.fitText(font, title,
                    (int) (Math.max(36, (listW - progW - 12) * 0.42f) / rowScale)),
                    0, 0, act ? 0xFFA7F3D0 : 0xFFE9D5FF, false);
            pPose.popMatrix();

            if (synH >= 18) {
                pPose.pushMatrix();
                pPose.translate(listX + 4, sy + 11.0f);
                pPose.scale(0.68f, 0.68f);
                gui.text(font, OriginArsenalUi.fitText(font, desc, (int) ((listW - 10) / 0.68f)),
                        0, 0, act ? 0xFF6EE7B7 : 0xFFC4B5FD, false);
                pPose.popMatrix();
            } else {
                int descX = listX + Math.max(66, (int) (listW * 0.40f));
                int descMaxW = Math.max(24, listX + listW - progW - 8 - descX);
                pPose.pushMatrix();
                pPose.translate(descX, rowTextY);
                pPose.scale(Math.max(0.58f, rowScale - 0.04f), Math.max(0.58f, rowScale - 0.04f));
                gui.text(font, OriginArsenalUi.fitText(font, desc, (int) (descMaxW / Math.max(0.58f, rowScale - 0.04f))),
                        0, 0, act ? 0xFF6EE7B7 : 0xFFC4B5FD, false);
                pPose.popMatrix();
            }
        }
        gui.disableScissor();
    }
}
