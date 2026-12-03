package net.arna.jcraft.client.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import me.shedaniel.autoconfig.AutoConfig;
import net.arna.jcraft.api.component.living.CommonStandComponent;
import net.arna.jcraft.api.stand.StandEntity;
import net.arna.jcraft.api.stand.StandInfo;
import net.arna.jcraft.api.stand.StandType;
import net.arna.jcraft.api.stand.StandTypeUtil;
import net.arna.jcraft.client.JClientConfig;
import net.arna.jcraft.client.JCraftClient;
import net.arna.jcraft.client.taunt.PlayerPoseTauntHandler;
import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.arna.jcraft.common.network.c2s.OriginLoadoutPacket;
import net.arna.jcraft.common.network.c2s.RadialMenuActionPacket;
import net.arna.jcraft.common.stand.OriginProfile;
import net.arna.jcraft.common.util.JUtils;
import net.arna.jcraft.platform.JComponentPlatformUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * Interactive Dynamic JoJo Radial Wheel Screen (default key: Y).
 * Supports dynamic 4..6+ Stand skins, clickable Origin Arsenal pill,
 * 150ms hold-vs-tap threshold, viewport-scaled radius, keyboard shortcuts, and center Guide medallion.
 */
public final class JoJoRadialWheelScreen extends Screen {
    public static final long OPEN_ANIM_DURATION_MS = 120L;
    public static final long HOLD_THRESHOLD_MS = 150L;

    private final long openTimeMs = System.currentTimeMillis();
    private int hoveredSlice = -1;
    private boolean hoveringCenter = false;
    private boolean hoveringArsenal = false;
    private boolean hoveringFlight = false;
    private boolean hoveringSafeBase = false;
    private int hoveringProfileIdx = -1;
    private int arsenalPillX, arsenalPillY, arsenalPillW, arsenalPillH;
    private int flightPillX, flightPillY, flightPillW, flightPillH;
    private int safeBasePillX, safeBasePillY, safeBasePillW, safeBasePillH;
    private int profileBarX, profileBarY, profilePillW, profilePillH;
    private boolean hasOriginPill = false;

    private static final String[] BASE_SLICE_KEYS = {
            "jcraft.radial.skin0",
            "jcraft.radial.skin1",
            "jcraft.radial.skin2",
            "jcraft.radial.skin3"
    };

    private static final String[] ACTION_SLICE_KEYS = {
            "jcraft.radial.pose_taunt",
            "jcraft.radial.pilot_mode",
            "jcraft.radial.toggle_hud",
            "jcraft.radial.open_config"
    };

    private static final String[] ACTION_SLICE_ICONS = {
            "ゴ Pose", "✦ Pilot", "◈ HUD", "⚙ Config"
    };

    public JoJoRadialWheelScreen() {
        super(Component.translatable("jcraft.radial.title"));
    }

    /**
     * Computes viewport-aware radial wheel radius for clean framing across GUI scales 1–4.
     */
    public static int computeScaledRadius(final int screenWidth, final int screenHeight, final int sliceCount) {
        int maxAllowed = Math.min((screenHeight - 96) / 2, (screenWidth - 96) / 2);
        int target = sliceCount > 8 ? 86 : 78;
        return Math.max(46, Math.min(maxAllowed, target));
    }

    /**
     * Smooth cubic ease-out pop-in scale in [0.72, 1.0].
     */
    public static float computeOpenScale(final long elapsedMs) {
        if (elapsedMs <= 0L) {
            return 0.72f;
        }
        if (elapsedMs >= OPEN_ANIM_DURATION_MS) {
            return 1.0f;
        }
        float t = elapsedMs / (float) OPEN_ANIM_DURATION_MS;
        float eased = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
        return Mth.lerp(eased, 0.72f, 1.0f);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x55090514);
    }

    private int getCurrentSkinSlots() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return 4;
        }
        StandType standType = JComponentPlatformUtils.getStandComponent(player).getType();
        if (standType == null || StandTypeUtil.isNone(standType)) {
            return 4;
        }
        return Math.max(4, standType.getData().getInfo().getSkinCount());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        final StandType standType = player != null ? JComponentPlatformUtils.getStandComponent(player).getType() : null;
        final boolean hasStand = standType != null && !StandTypeUtil.isNone(standType);
        final int activeSkin = (player != null && hasStand) ? JComponentPlatformUtils.getStandComponent(player).getSkin() : -1;
        final int skinCount = hasStand ? standType.getData().getInfo().getSkinCount() : 0;
        final int skinSlots = hasStand ? Math.max(4, skinCount) : 4;
        final int totalSlices = skinSlots + 4;
        final int radius = computeScaledRadius(this.width, this.height, totalSlices);
        final StandEntity<?, ?> activeStand = player != null ? JUtils.getStand(player) : null;
        final boolean pilotActive = activeStand != null && activeStand.isRemote();
        final boolean hudOn = JClientConfig.getInstance().isAnimeHudEnabled();

        final int cx = this.width / 2;
        final int cy = this.height / 2;
        final double dx = mouseX - cx;
        final double dy = mouseY - cy;
        final double dist = Math.hypot(dx, dy);

        hasOriginPill = (standType == net.arna.jcraft.api.registry.JStandTypeRegistry.ORIGIN.get());
        final CommonStandComponent standComp = player != null ? JComponentPlatformUtils.getStandComponent(player) : null;
        final boolean flightOn = standComp != null && standComp.isOriginSovereignFlight();
        final boolean safeBaseOn = standComp != null && standComp.isOriginSafeBase();
        boolean prevArsenal = hoveringArsenal;
        boolean prevFlight = hoveringFlight;
        boolean prevSafeBase = hoveringSafeBase;
        int prevProfileIdx = hoveringProfileIdx;
        hoveringFlight = false;
        hoveringSafeBase = false;
        hoveringProfileIdx = -1;
        if (hasOriginPill) {
            Component arsenalPill = Component.translatable("jcraft.radial.origin_arsenal");
            arsenalPillW = Math.max(66, this.font.width(arsenalPill) + 14);
            arsenalPillH = 14;
            arsenalPillX = cx - arsenalPillW / 2;
            arsenalPillY = cy + 16;
            hoveringArsenal = mouseX >= arsenalPillX && mouseX <= arsenalPillX + arsenalPillW
                    && mouseY >= arsenalPillY && mouseY <= arsenalPillY + arsenalPillH;

            final int approxBoxW = radius < 64 ? 54 : (totalSlices > 8 ? 60 : 68);
            final int rightWheelEdge = cx + radius + approxBoxW / 2;
            final int sideGap = this.width - rightWheelEdge - 8;
            final int quickW = sideGap >= 74 ? Math.min(88, sideGap) : Math.min(82, this.width - 8);
            final int quickX = sideGap >= 74 ? rightWheelEdge + 8 : (this.width - quickW - 4);
            final int quickY = sideGap >= 74 ? Math.max(8, cy - 28) : 6;

            flightPillX = quickX;
            flightPillY = quickY;
            flightPillW = quickW;
            flightPillH = 15;
            hoveringFlight = mouseX >= flightPillX && mouseX <= flightPillX + flightPillW
                    && mouseY >= flightPillY && mouseY <= flightPillY + flightPillH;

            safeBasePillX = quickX;
            safeBasePillY = quickY + 18;
            safeBasePillW = quickW;
            safeBasePillH = 15;
            hoveringSafeBase = mouseX >= safeBasePillX && mouseX <= safeBasePillX + safeBasePillW
                    && mouseY >= safeBasePillY && mouseY <= safeBasePillY + safeBasePillH;

            profileBarX = quickX;
            profileBarY = quickY + 36;
            profilePillW = Math.max(15, (quickW - 6) / 4);
            profilePillH = 14;
            for (int p = 0; p < 4; p++) {
                int px = profileBarX + p * (profilePillW + 2);
                if (mouseX >= px && mouseX <= px + profilePillW
                        && mouseY >= profileBarY && mouseY <= profileBarY + profilePillH) {
                    hoveringProfileIdx = p;
                    break;
                }
            }
        } else {
            hoveringArsenal = false;
        }
        if (((hoveringArsenal && !prevArsenal)
                || (hoveringFlight && !prevFlight)
                || (hoveringSafeBase && !prevSafeBase)
                || (hoveringProfileIdx >= 0 && hoveringProfileIdx != prevProfileIdx)) && player != null) {
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, 1.6F);
        }

        boolean hoveringQuick = hoveringArsenal || hoveringFlight || hoveringSafeBase || hoveringProfileIdx >= 0;
        boolean prevCenter = hoveringCenter;
        hoveringCenter = !hoveringQuick && Math.abs(dx) <= 32 && Math.abs(dy) <= 14;
        if (hoveringCenter && !prevCenter && player != null) {
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, 1.6F);
        }

        final double minHoverDist = Math.max(20.0, radius * 0.30);
        if (!hoveringCenter && !hoveringQuick && dist >= minHoverDist) {
            double angle = Math.atan2(dy, dx) + Math.PI / 2.0;
            if (angle < 0) angle += Math.PI * 2.0;
            int newSlice = ((int) Math.floor((angle + Math.PI / totalSlices) / (Math.PI * 2.0 / totalSlices))) % totalSlices;
            if (newSlice != hoveredSlice && player != null) {
                player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, 1.6F);
            }
            hoveredSlice = newSlice;
        } else {
            hoveredSlice = -1;
        }

        // Equipped Stand header pill cleanly above the wheel
        final Component standHeader = hasStand
                ? Component.literal("★ ").append(standType.getData().getInfo().getName())
                : Component.translatable("jcraft.radial.no_stand");
        final int headerW = Math.min(this.width - 12, Math.max(96, this.font.width(standHeader) + 18));
        final int headerY = Math.max(4, cy - radius - 30);
        graphics.fill(cx - headerW / 2, headerY, cx + headerW / 2, headerY + 15, 0xCC160C28);
        graphics.outline(cx - headerW / 2, headerY, headerW, 15, hasStand ? 0xFFD4AF37 : 0x669CA3AF);
        graphics.centeredText(this.font, standHeader, cx, headerY + 4, hasStand ? 0xFFFDE68A : 0xFF9CA3AF);

        final float openScale = computeOpenScale(System.currentTimeMillis() - openTimeMs);

        // Interactive center medallion -> Opens Stand & Gameplay Guide on click (or G)
        int medBg = hoveringCenter ? 0xEE3B0764 : 0xDD1A0B2E;
        int medBorder = hoveringCenter ? 0xFFFDE047 : 0xFFD4AF37;
        graphics.fill(cx - 32, cy - 13, cx + 32, cy + 13, medBg);
        graphics.outline(cx - 32, cy - 13, 64, 26, medBorder);
        graphics.centeredText(this.font, Component.translatable("jcraft.radial.guide_center"), cx, cy - 4,
                hoveringCenter ? 0xFFFDE047 : 0xFFFDE68A);

        // Interactive clickable Origin Arsenal pill + Origin quick toggles
        if (hasOriginPill) {
            Component arsenalPill = Component.translatable("jcraft.radial.origin_arsenal");
            int aBg = hoveringArsenal ? 0xEE4C1D95 : 0xDD240F42;
            int aBorder = hoveringArsenal ? 0xFFFDE047 : 0xFFC084FC;
            graphics.fill(arsenalPillX, arsenalPillY, arsenalPillX + arsenalPillW, arsenalPillY + arsenalPillH, aBg);
            graphics.outline(arsenalPillX, arsenalPillY, arsenalPillW, arsenalPillH, aBorder);
            graphics.centeredText(this.font, arsenalPill, cx, arsenalPillY + 3,
                    hoveringArsenal ? 0xFFFDE047 : 0xFFE9D5FF);

            int fBg = hoveringFlight ? 0xEE2E1065 : (flightOn ? 0xDD0F2E28 : 0xCC160C28);
            int fBorder = hoveringFlight ? 0xFFFDE047 : (flightOn ? 0xFF34D399 : 0x889333EA);
            int fText = hoveringFlight ? 0xFFFDE047 : (flightOn ? 0xFFA7F3D0 : 0xFFE9D5FF);
            graphics.fill(flightPillX, flightPillY, flightPillX + flightPillW, flightPillY + flightPillH, fBg);
            graphics.outline(flightPillX, flightPillY, flightPillW, flightPillH, fBorder);
            Component flightLabel = Component.translatable(
                    flightOn ? "jcraft.radial.origin_flight_on" : "jcraft.radial.origin_flight_off");
            graphics.centeredText(this.font, flightLabel, flightPillX + flightPillW / 2, flightPillY + 4, fText);

            int bBg = hoveringSafeBase ? 0xEE2E1065 : (safeBaseOn ? 0xDD0F2438 : 0xCC160C28);
            int bBorder = hoveringSafeBase ? 0xFFFDE047 : (safeBaseOn ? 0xFF38BDF8 : 0x889333EA);
            int bText = hoveringSafeBase ? 0xFFFDE047 : (safeBaseOn ? 0xFFBAE6FD : 0xFFE9D5FF);
            graphics.fill(safeBasePillX, safeBasePillY, safeBasePillX + safeBasePillW, safeBasePillY + safeBasePillH, bBg);
            graphics.outline(safeBasePillX, safeBasePillY, safeBasePillW, safeBasePillH, bBorder);
            Component baseLabel = Component.translatable(
                    safeBaseOn ? "jcraft.radial.origin_safe_base_on" : "jcraft.radial.origin_safe_base_off");
            graphics.centeredText(this.font, baseLabel, safeBasePillX + safeBasePillW / 2, safeBasePillY + 4, bText);

            for (int p = 0; p < 4; p++) {
                int px = profileBarX + p * (profilePillW + 2);
                boolean hasProf = standComp != null && standComp.getOriginProfile(p) != null;
                boolean pHov = hoveringProfileIdx == p;
                int pBg = pHov ? 0xEE3B0764 : (hasProf ? 0xCC1E1036 : 0x77100C1A);
                int pBorder = pHov ? 0xFFFDE047 : (hasProf ? 0xFFC084FC : 0x444B5563);
                int pCol = pHov ? 0xFFFDE047 : (hasProf ? 0xFFE9D5FF : 0xFF6B7280);
                graphics.fill(px, profileBarY, px + profilePillW, profileBarY + profilePillH, pBg);
                graphics.outline(px, profileBarY, profilePillW, profilePillH, pBorder);
                graphics.centeredText(this.font, "F" + (p + 1), px + profilePillW / 2, profileBarY + 3, pCol);
            }
        }

        // Dynamic radial cards arranged around the center with smooth open scale-in
        final float scaledRadius = radius * openScale;
        final int boxW = radius < 64 ? 54 : (totalSlices > 8 ? 60 : 68);
        final int boxH = radius < 64 ? 20 : 22;

        for (int i = 0; i < totalSlices; i++) {
            double theta = -Math.PI / 2.0 + i * (Math.PI * 2.0 / totalSlices);
            int sx = cx + (int) Math.round(Math.cos(theta) * scaledRadius);
            int sy = cy + (int) Math.round(Math.sin(theta) * scaledRadius);
            boolean selected = (i == hoveredSlice);

            boolean isSkinSlice = i < skinSlots;
            boolean skinAvailable = !isSkinSlice || (hasStand && i < skinCount);
            boolean isEquippedSkin = isSkinSlice && hasStand && i == activeSkin;
            int actionIdx = i - skinSlots;

            int bx = Mth.clamp(sx - boxW / 2, 4, this.width - boxW - 4);
            int by = Mth.clamp(sy - boxH / 2, 4, this.height - boxH - 4);
            int centerBoxX = bx + boxW / 2;
            int centerBoxY = by + boxH / 2;

            int bg;
            int border;
            int textCol;
            if (!skinAvailable) {
                bg = 0x77100C1A;
                border = selected ? 0x886B7280 : 0x444B5563;
                textCol = 0xFF6B7280;
            } else if (selected) {
                bg = 0xEE3B0764;
                border = 0xFFFACC15;
                textCol = 0xFFFDE047;
            } else if (isEquippedSkin) {
                bg = 0xDD122620;
                border = 0xFF34D399;
                textCol = 0xFFA7F3D0;
            } else if (actionIdx == 1 && pilotActive) {
                bg = 0xDD0E2233;
                border = 0xFF38BDF8;
                textCol = 0xFF7DD3FC;
            } else {
                bg = 0xCC160C28;
                border = 0x99A855F7;
                textCol = 0xFFE9D5FF;
            }

            graphics.fill(bx, by, bx + boxW, by + boxH, bg);
            graphics.outline(bx, by, boxW, boxH, border);

            String label = isSkinSlice ? ("★" + i) : ACTION_SLICE_ICONS[actionIdx];
            if (isEquippedSkin) {
                label = "✓ " + label;
            } else if (actionIdx == 2) {
                label = hudOn ? "◈ HUD ●" : "◈ HUD ○";
            } else if (actionIdx == 1 && pilotActive) {
                label = "✦ Pilot ●";
            }
            graphics.centeredText(this.font, label, centerBoxX, centerBoxY - 4, textCol);

            if (i < 10) {
                String hotkey = Integer.toString(i == 9 ? 0 : i + 1);
                var pose = graphics.pose();
                pose.pushMatrix();
                pose.translate(bx + 3, by + 2);
                pose.scale(0.60f, 0.60f);
                graphics.text(this.font, hotkey, 0, 0, skinAvailable ? 0x99C4B5FD : 0x556B7280, false);
                pose.popMatrix();
            }
        }

        // Contextual footer description below the wheel
        final Component footerMsg;
        final int footerCol;
        if (hoveringArsenal) {
            footerMsg = Component.translatable("jcraft.radial.open_arsenal");
            footerCol = 0xFFFDE047;
        } else if (hoveringFlight) {
            footerMsg = Component.translatable("jcraft.radial.origin_flight.hint");
            footerCol = flightOn ? 0xFF34D399 : 0xFFFDE68A;
        } else if (hoveringSafeBase) {
            footerMsg = Component.translatable("jcraft.radial.origin_safe_base.hint");
            footerCol = safeBaseOn ? 0xFF38BDF8 : 0xFFFDE68A;
        } else if (hoveringProfileIdx >= 0) {
            OriginProfile prof = standComp != null ? standComp.getOriginProfile(hoveringProfileIdx) : null;
            if (prof != null) {
                footerMsg = Component.translatable("jcraft.radial.origin_profile_load", hoveringProfileIdx + 1, prof.name());
                footerCol = 0xFFFDE047;
            } else {
                footerMsg = Component.translatable("jcraft.radial.origin_profile_empty", hoveringProfileIdx + 1);
                footerCol = 0xFF9CA3AF;
            }
        } else if (hoveringCenter) {
            footerMsg = Component.translatable("jcraft.radial.open_guide");
            footerCol = 0xFFFDE047;
        } else if (hoveredSlice >= 0 && hoveredSlice < totalSlices) {
            if (hoveredSlice < skinSlots) {
                if (!hasStand || hoveredSlice >= skinCount) {
                    footerMsg = Component.translatable("jcraft.radial.skin_unavailable");
                    footerCol = 0xFF9CA3AF;
                } else {
                    footerMsg = resolveSkinHoverLabel(standType.getData().getInfo(), hoveredSlice, hoveredSlice == activeSkin);
                    footerCol = hoveredSlice == activeSkin ? 0xFF34D399 : 0xFFFDE68A;
                }
            } else {
                int actionIdx = hoveredSlice - skinSlots;
                footerMsg = Component.translatable(ACTION_SLICE_KEYS[actionIdx]);
                footerCol = 0xFFFDE68A;
            }
        } else {
            footerMsg = Component.translatable("jcraft.radial.hint");
            footerCol = 0xFFC4B5FD;
        }
        final int footerY = Math.min(this.height - 14, cy + radius + 22);
        graphics.centeredText(this.font, footerMsg, cx, footerY, footerCol);
    }

    private static Component resolveSkinHoverLabel(final StandInfo info, final int skinIndex, final boolean equipped) {
        final Component baseLabel;
        if (skinIndex == 0) {
            baseLabel = Component.translatable("jcraft.radial.skin0");
        } else {
            List<Component> names = info.getSkinNames();
            if (skinIndex - 1 >= 0 && skinIndex - 1 < names.size()) {
                baseLabel = Component.translatable("jcraft.radial.skin_named", skinIndex, names.get(skinIndex - 1));
            } else if (skinIndex < BASE_SLICE_KEYS.length) {
                baseLabel = Component.translatable(BASE_SLICE_KEYS[skinIndex]);
            } else {
                baseLabel = Component.translatable("jcraft.radial.skin_named", skinIndex, Component.literal("Skin " + skinIndex));
            }
        }
        if (equipped) {
            return baseLabel.copy().append(" ").append(Component.translatable("jcraft.radial.active_tag"));
        }
        return baseLabel;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (hoveringArsenal && hasOriginPill) {
                Minecraft.getInstance().gui.setScreen(new OriginArsenalScreen(null));
                return true;
            }
            if (hoveringFlight && hasOriginPill) {
                triggerOriginFlightToggle();
                return true;
            }
            if (hoveringSafeBase && hasOriginPill) {
                triggerOriginSafeBaseToggle();
                return true;
            }
            if (hoveringProfileIdx >= 0 && hasOriginPill) {
                triggerOriginQuickProfile(hoveringProfileIdx);
                return true;
            }
            if (hoveringCenter) {
                Minecraft.getInstance().gui.setScreen(new StandGuideScreen(null));
                return true;
            }
            if (hoveredSlice >= 0) {
                executeSlice(hoveredSlice);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (JCraftClient.RADIAL_MENU_KEY != null && JCraftClient.RADIAL_MENU_KEY.getParent().matches(event)) {
            if (System.currentTimeMillis() - openTimeMs >= HOLD_THRESHOLD_MS) {
                onClose();
            }
            return true;
        }
        int key = event.key();
        int skinSlots = getCurrentSkinSlots();
        int totalSlices = skinSlots + 4;
        if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) {
            int idx = key - InputConstants.KEY_1;
            if (idx < totalSlices) {
                executeSlice(idx);
                return true;
            }
        }
        if (key == InputConstants.KEY_0 && totalSlices >= 10) {
            executeSlice(9);
            return true;
        }
        if (key == InputConstants.KEY_G) {
            Minecraft.getInstance().gui.setScreen(new StandGuideScreen(null));
            return true;
        }
        if (key == InputConstants.KEY_A) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && JComponentPlatformUtils.getStandComponent(player).getType()
                    == net.arna.jcraft.api.registry.JStandTypeRegistry.ORIGIN.get()) {
                Minecraft.getInstance().gui.setScreen(new OriginArsenalScreen(null));
                return true;
            }
        }
        if (hasOriginPill) {
            if (key == InputConstants.KEY_F) {
                triggerOriginFlightToggle();
                return true;
            }
            if (key == InputConstants.KEY_B) {
                triggerOriginSafeBaseToggle();
                return true;
            }
            if (key >= InputConstants.KEY_F1 && key <= InputConstants.KEY_F4) {
                triggerOriginQuickProfile(key - InputConstants.KEY_F1);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void triggerOriginFlightToggle() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
            boolean next = !comp.isOriginSovereignFlight();
            comp.setOriginSovereignFlight(next);
            if (JUtils.getStand(player) instanceof OriginEntity origin) {
                origin.setSovereignFlight(next);
            }
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.35F, next ? 1.35F : 0.90F);
        }
        OriginLoadoutPacket.sendToggleFlight();
    }

    private void triggerOriginSafeBaseToggle() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
            boolean next = !comp.isOriginSafeBase();
            comp.setOriginSafeBase(next);
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.35F, next ? 1.25F : 0.85F);
        }
        OriginLoadoutPacket.sendToggleSafeBase();
    }

    private void triggerOriginQuickProfile(int idx) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
        OriginProfile prof = comp.getOriginProfile(idx);
        if (prof == null) {
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, 0.70F);
            return;
        }
        OriginLoadoutPacket.sendLoadProfile(idx);
        player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.40F, 1.45F);
        onClose();
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (JCraftClient.RADIAL_MENU_KEY != null && JCraftClient.RADIAL_MENU_KEY.getParent().matches(event)) {
            long heldMs = System.currentTimeMillis() - openTimeMs;
            if (heldMs < HOLD_THRESHOLD_MS) {
                // Quick tap keeps the wheel open in toggle mode for comfortable mouse selection
                return true;
            }
            if (hoveringArsenal && hasOriginPill) {
                Minecraft.getInstance().gui.setScreen(new OriginArsenalScreen(null));
            } else if (hoveringCenter) {
                Minecraft.getInstance().gui.setScreen(new StandGuideScreen(null));
            } else if (hoveredSlice >= 0) {
                executeSlice(hoveredSlice);
            } else {
                onClose();
            }
            return true;
        }
        return super.keyReleased(event);
    }

    private void executeSlice(int slice) {
        Minecraft mc = Minecraft.getInstance();
        int skinSlots = getCurrentSkinSlots();
        if (slice < skinSlots) {
            LocalPlayer player = mc.player;
            if (player != null) {
                CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
                StandType st = comp.getType();
                if (st == null || StandTypeUtil.isNone(st) || slice >= st.getData().getInfo().getSkinCount()) {
                    return; // Gracefully ignore unavailable skin slot
                }
            }
            RadialMenuActionPacket.sendSkin(slice);
            onClose();
            return;
        }
        int actionIdx = slice - skinSlots;
        switch (actionIdx) {
            case 0 -> {
                RadialMenuActionPacket.send(RadialMenuActionPacket.ACTION_POSE_TAUNT);
                PlayerPoseTauntHandler.triggerClientEffects(mc);
                onClose();
            }
            case 1 -> {
                RadialMenuActionPacket.send(RadialMenuActionPacket.ACTION_TOGGLE_PILOT);
                onClose();
            }
            case 2 -> {
                JClientConfig cfg = JClientConfig.getInstance();
                cfg.setAnimeHudEnabled(!cfg.isAnimeHudEnabled());
                try {
                    AutoConfig.getConfigHolder(JClientConfig.class).save();
                } catch (Throwable ignored) {}
                onClose();
            }
            case 3 -> mc.gui.setScreen(new JCraftConfigScreen(null));
            default -> onClose();
        }
    }
}
