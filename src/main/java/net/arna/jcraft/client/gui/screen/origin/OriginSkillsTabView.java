package net.arna.jcraft.client.gui.screen.origin;

import net.arna.jcraft.api.attack.enums.MoveClass;
import net.arna.jcraft.api.attack.moves.AbstractMove;
import net.arna.jcraft.api.attack.moves.AbstractSimpleAttack;
import net.arna.jcraft.client.gui.hud.JCraftAbilityHud;
import net.arna.jcraft.client.gui.screen.origin.OriginArsenalUi.PillRect;
import net.arna.jcraft.common.stand.OriginSkillCatalog;
import net.arna.jcraft.common.util.CooldownType;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Tab 0 view for {@link net.arna.jcraft.client.gui.screen.OriginArsenalScreen}:
 * category pills, preset pills, scissored skill list rows, and scrollbar.
 */
@Environment(EnvType.CLIENT)
public final class OriginSkillsTabView {
    private final List<PillRect> categoryPills = new ArrayList<>();
    private final List<PillRect> presetPills = new ArrayList<>();

    public void rebuildLayout(
            int listX, int listW, int catBarY, int presetBarY,
            Consumer<OriginSkillCatalog.SkillCategory> onSelectCategory,
            Consumer<OriginSkillCatalog.LoadoutPreset> onApplyPreset,
            Runnable onResetDefault) {
        categoryPills.clear();
        OriginSkillCatalog.SkillCategory[] cats = OriginSkillCatalog.SkillCategory.values();
        int cGap = 2;
        int cW = Math.max(14, (listW - cGap * (cats.length - 1)) / cats.length);
        for (int i = 0; i < cats.length; i++) {
            OriginSkillCatalog.SkillCategory cat = cats[i];
            int px = listX + i * (cW + cGap);
            categoryPills.add(new PillRect(px, catBarY, cW, 12, () -> onSelectCategory.accept(cat)));
        }

        presetPills.clear();
        List<OriginSkillCatalog.LoadoutPreset> presets = OriginSkillCatalog.getPresets();
        int count = presets.size() + 1;
        int pGap = 2;
        int pW = Math.max(18, (listW - pGap * (count - 1)) / count);
        for (int i = 0; i < presets.size(); i++) {
            OriginSkillCatalog.LoadoutPreset preset = presets.get(i);
            int px = listX + i * (pW + pGap);
            presetPills.add(new PillRect(px, presetBarY, pW, 13, () -> onApplyPreset.accept(preset)));
        }
        presetPills.add(new PillRect(listX + presets.size() * (pW + pGap), presetBarY, pW, 13, onResetDefault));
    }

    public boolean handleClick(double mx, double my) {
        for (PillRect pill : categoryPills) {
            if (pill.contains(mx, my)) {
                pill.action().run();
                return true;
            }
        }
        for (PillRect pill : presetPills) {
            if (pill.contains(mx, my)) {
                pill.action().run();
                return true;
            }
        }
        return false;
    }

    public @Nullable OriginSkillCatalog.SkillEntry render(
            GuiGraphicsExtractor gui, Font font, int mouseX, int mouseY,
            int listX, int listW, int listY, int listBottom,
            int rowH, int rowGap, int scrollPixels, int maxScroll,
            OriginSkillCatalog.SkillCategory selectedCategory,
            MoveClass selectedSlot, int selectedSkillIdx,
            EnumMap<MoveClass, String> localLoadout,
            List<OriginSkillCatalog.SkillEntry> filteredSkills) {
        OriginSkillCatalog.SkillCategory[] cats = OriginSkillCatalog.SkillCategory.values();
        for (int i = 0; i < Math.min(cats.length, categoryPills.size()); i++) {
            PillRect p = categoryPills.get(i);
            OriginSkillCatalog.SkillCategory cat = cats[i];
            boolean sel = (cat == selectedCategory);
            boolean hov = p.contains(mouseX, mouseY);
            gui.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(),
                    sel ? 0xEE3B0764 : (hov ? 0xDD25133E : 0xBB140D24));
            gui.outline(p.x(), p.y(), p.w(), p.h(),
                    sel ? 0xFFE879F9 : (hov ? 0xFFA855F7 : 0x557C3AED));
            String cLabel = Component.translatable(cat.getTranslationKey()).getString();
            OriginArsenalUi.drawScaledCenteredText(gui, font, cLabel, p.x() + p.w() / 2.0f, p.y() + 3.0f,
                    0.68f, p.w() - 4, sel ? 0xFFFDE68A : 0xFFD8B4FE);
        }

        List<OriginSkillCatalog.LoadoutPreset> presets = OriginSkillCatalog.getPresets();
        for (int i = 0; i < presetPills.size(); i++) {
            PillRect p = presetPills.get(i);
            boolean isReset = (i >= presets.size());
            boolean hov = p.contains(mouseX, mouseY);
            gui.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(),
                    hov ? (isReset ? 0xDD3F1522 : 0xEE2B1648) : (isReset ? 0xBB230D16 : 0xBB18102C));
            gui.outline(p.x(), p.y(), p.w(), p.h(),
                    hov ? (isReset ? 0xFFF87171 : 0xFFC084FC) : (isReset ? 0x77EF4444 : 0x669333EA));
            String pLabel = isReset
                    ? Component.translatable("jcraft.origin.arsenal.reset").getString()
                    : Component.translatable(presets.get(i).titleKey()).getString();
            OriginArsenalUi.drawScaledCenteredText(gui, font, pLabel, p.x() + p.w() / 2.0f, p.y() + 3.5f,
                    0.70f, p.w() - 4, isReset ? 0xFFFCA5A5 : 0xFFE9D5FF);
        }

        OriginSkillCatalog.SkillEntry hoveredSkill = null;
        String currentEquippedId = localLoadout.get(selectedSlot);

        gui.enableScissor(listX - 1, listY, listX + listW + 1, listBottom);
        if (filteredSkills.isEmpty()) {
            gui.centeredText(font, Component.translatable("jcraft.origin.arsenal.no_results"),
                    listX + listW / 2, listY + 24, 0xFF9CA3AF);
        } else {
            for (int i = 0; i < filteredSkills.size(); i++) {
                OriginSkillCatalog.SkillEntry entry = filteredSkills.get(i);
                int ry = listY + i * (rowH + rowGap) - scrollPixels;
                if (ry + rowH < listY || ry > listBottom) {
                    continue;
                }
                boolean equipped = entry.id().equals(currentEquippedId);
                boolean cursorSel = (i == selectedSkillIdx);
                MoveClass otherOwner = equipped ? null : OriginSkillCatalog.findSlotContaining(localLoadout, selectedSlot, entry.id());
                boolean rowHover = mouseX >= listX && mouseX <= listX + listW
                        && mouseY >= Math.max(listY, ry) && mouseY <= Math.min(listBottom, ry + rowH);
                if (rowHover) {
                    hoveredSkill = entry;
                }

                int bg = equipped ? 0xDD1A2E2A : (cursorSel ? 0xEE351759 : (otherOwner != null ? 0xCC1E2038 : (rowHover ? 0xEE2B1648 : 0xAA150E26)));
                int border = cursorSel ? 0xFFFBBF24 : (equipped ? 0xFF34D399 : (otherOwner != null ? 0xFF38BDF8 : (rowHover ? 0xFFE879F9 : 0x557C3AED)));
                gui.fill(listX, ry, listX + listW, ry + rowH, bg);
                gui.outline(listX, ry, listW, rowH, border);

                JCraftAbilityHud.renderIcon(gui, listX + 2, ry + 1, entry.standId(), entry.getIconName());

                AbstractMove<?, ?> move = entry.templateMove();
                String moveTitle = move.getName().getString();
                if (equipped) {
                    moveTitle = "✓ " + moveTitle;
                } else if (otherOwner != null) {
                    moveTitle = "⇄ " + moveTitle;
                } else if (cursorSel) {
                    moveTitle = "➤ " + moveTitle;
                }
                String standTitle = entry.standType().getData().getInfo().getName().getString()
                        + " [" + entry.sourceSlot().getFriendlyName().getString() + "]";

                int rightPad = 6;
                float standScale = 0.78f;
                int maxStandW = Math.max(32, listW / 3);
                String fittedStand = OriginArsenalUi.fitText(font, standTitle, (int) (maxStandW / standScale));
                int standW = Math.round(font.width(fittedStand) * standScale);
                var tPose = gui.pose();
                tPose.pushMatrix();
                tPose.translate(listX + listW - standW - rightPad, ry + 3);
                tPose.scale(standScale, standScale);
                gui.text(font, fittedStand, 0, 0, equipped ? 0xFF6EE7B7 : (otherOwner != null ? 0xFF7DD3FC : 0xFFC084FC), false);
                tPose.popMatrix();

                int textLeft = listX + 26;
                int titleMaxW = Math.max(40, listW - 32 - standW - rightPad);
                gui.text(font, OriginArsenalUi.fitText(font, moveTitle, titleMaxW), textLeft, ry + 3,
                        equipped ? 0xFFA7F3D0 : (otherOwner != null ? 0xFFBAE6FD : 0xFFF3E8FF), true);

                String actionTag = equipped
                        ? Component.translatable("jcraft.origin.arsenal.equipped_btn").getString()
                        : (otherOwner != null
                                ? Component.translatable("jcraft.origin.arsenal.swap_btn", slotKeyBadge(otherOwner)).getString()
                                : Component.translatable("jcraft.origin.arsenal.equip_btn").getString());
                float actScale = 0.72f;
                int actW = Math.min(Math.max(24, listW / 4), Math.round(font.width(actionTag) * actScale) + 6);
                int actX = listX + listW - actW - 4;
                int actY = ry + 13;
                int pillFill = equipped ? 0xCC064E3B : (otherOwner != null ? 0xCC0C3547 : (rowHover ? 0xEE581C87 : 0x99261342));
                int pillBorder = equipped ? 0xFF34D399 : (otherOwner != null ? 0xFF38BDF8 : (rowHover ? 0xFFE879F9 : 0x889333EA));
                int pillText = equipped ? 0xFFA7F3D0 : (otherOwner != null ? 0xFFBAE6FD : (rowHover ? 0xFFFDE68A : 0xFFC4B5FD));
                gui.fill(actX, actY, actX + actW, actY + 10, pillFill);
                gui.outline(actX, actY, actW, 10, pillBorder);
                OriginArsenalUi.drawScaledCenteredText(gui, font, actionTag, actX + actW / 2.0f, actY + 2.0f,
                        actScale, actW - 2, pillText);

                String dmgStr = (move instanceof AbstractSimpleAttack<?, ?> atk)
                        ? String.format(Locale.ROOT, "%.1f", atk.getDamage())
                        : "-";
                String cdStr = String.format(Locale.ROOT, "%.1f", move.getCooldown() / 20.0f);
                String catStr = Component.translatable(entry.category().getTranslationKey()).getString();
                String stats = Component.translatable("jcraft.origin.arsenal.stats",
                        dmgStr, cdStr, move.getArmor(), catStr).getString();
                int statsMaxW = Math.max(36, listW - 32 - (actW + 8));
                tPose.pushMatrix();
                tPose.translate(textLeft, ry + 15);
                tPose.scale(0.80f, 0.80f);
                gui.text(font, OriginArsenalUi.fitText(font, stats, (int) (statsMaxW / 0.80f)), 0, 0, 0xFFA78BFA, false);
                tPose.popMatrix();
            }
        }
        gui.disableScissor();
        gui.fill(listX, listBottom + 1, listX + listW, listBottom + 2, 0x667C3AED);

        if (maxScroll > 0) {
            int barH = listBottom - listY;
            int thumbH = Math.max(16, (int) (barH * (barH / (double) (barH + maxScroll))));
            int thumbY = listY + (int) ((barH - thumbH) * (scrollPixels / (double) maxScroll));
            gui.fill(listX + listW - 3, listY, listX + listW - 1, listBottom, 0x337C3AED);
            gui.fill(listX + listW - 3, thumbY, listX + listW - 1, thumbY + thumbH, 0xFFC084FC);
        }
        return hoveredSkill;
    }

    private static String slotKeyBadge(MoveClass slot) {
        CooldownType ct = slot.getDefaultCooldownType();
        return ct != null ? JCraftAbilityHud.cooldownTypeToKeybind(ct, true) : slot.name();
    }
}
