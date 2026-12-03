package net.arna.jcraft.client.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.arna.jcraft.api.attack.enums.MoveClass;
import net.arna.jcraft.api.component.living.CommonCooldownsComponent;
import net.arna.jcraft.api.component.living.CommonStandComponent;
import net.arna.jcraft.api.registry.JSoundRegistry;
import net.arna.jcraft.api.registry.JStandTypeRegistry;
import net.arna.jcraft.api.stand.StandType;
import net.arna.jcraft.client.JCraftClient;
import net.arna.jcraft.client.gui.hud.JCraftAbilityHud;
import net.arna.jcraft.client.gui.screen.origin.OriginArsenalUi;
import net.arna.jcraft.client.gui.screen.origin.OriginArsenalUi.ChromaBar;
import net.arna.jcraft.client.gui.screen.origin.OriginArsenalUi.PillRect;
import net.arna.jcraft.client.gui.screen.origin.OriginPendingLoadoutManager;
import net.arna.jcraft.client.gui.screen.origin.OriginProfilesTabView;
import net.arna.jcraft.client.gui.screen.origin.OriginSkillsTabView;
import net.arna.jcraft.client.gui.screen.origin.OriginStudioTabView;
import net.arna.jcraft.common.config.JServerConfig;
import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.arna.jcraft.common.network.c2s.OriginLoadoutPacket;
import net.arna.jcraft.common.network.c2s.RadialMenuActionPacket;
import net.arna.jcraft.common.stand.OriginProfile;
import net.arna.jcraft.common.stand.OriginSkillCatalog;
import net.arna.jcraft.common.stand.OriginSynergy;
import net.arna.jcraft.common.util.CooldownType;
import net.arna.jcraft.common.util.JUtils;
import net.arna.jcraft.platform.JComponentPlatformUtils;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Interactive Dark-Obsidian & Violet Origin Arsenal screen delegating each tab to modular view components
 * and adapting layout cleanly for GUI Scale 1–4.
 */
@Environment(EnvType.CLIENT)
public class OriginArsenalScreen extends Screen {
    public static final int TAB_SKILLS = 0;
    public static final int TAB_STUDIO = 1;
    private static final int PREVIEW_ENTITY_ID = -1337;
    public static final int TAB_PROFILES = 2;

    private static final int ROW_H = 25;
    private static final int ROW_GAP = 3;
    private static final int SCROLL_STEP = 20;

    private final @Nullable Screen parent;
    private final EnumMap<MoveClass, String> localLoadout = new EnumMap<>(MoveClass.class);
    private final List<StandType> availableStands = new ArrayList<>();
    private final List<OriginSkillCatalog.SkillEntry> filteredSkills = new ArrayList<>();
    private final List<PillRect> tabPills = new ArrayList<>();

    private final OriginSkillsTabView skillsTabView = new OriginSkillsTabView();
    private final OriginStudioTabView studioTabView = new OriginStudioTabView();
    private final OriginProfilesTabView profilesTabView = new OriginProfilesTabView();

    private int activeTab = TAB_SKILLS;
    private MoveClass selectedSlot = MoveClass.SPECIAL1;
    private OriginSkillCatalog.SkillCategory selectedCategory = OriginSkillCatalog.SkillCategory.ALL;
    private int standFilterIdx = -1;
    private String searchQuery = "";
    private int scrollPixels = 0;
    private int selectedSkillIdx = 0;

    private @Nullable OriginEntity previewOrigin;
    private boolean rendered3DPreview = false;
    private float previewYawDeg = 28.0f;
    private float previewPitchDeg = -8.0f;
    private boolean autoSpin = true;
    private boolean draggingPreview = false;
    private OriginEntity.State previewAnimState = OriginEntity.State.IDLE;
    private int previewAnimTicks = 0;
    private boolean chromaEnabled = false;
    private int chromaR = 168;
    private int chromaG = 40;
    private int chromaB = 255;
    private int draggingChromaChannel = -1;
    private boolean chromaDirtyOnRelease = false;

    private final String[] profileDraftNames = {
            OriginProfile.defaultNameForSlot(0),
            OriginProfile.defaultNameForSlot(1),
            OriginProfile.defaultNameForSlot(2),
            OriginProfile.defaultNameForSlot(3)
    };
    private int editingProfileIdx = -1;
    private int lastSeenLoadoutVersion = -1;

    private OriginSynergy.SynergySummary cachedSynergies = OriginSynergy.SynergySummary.EMPTY;

    private EditBox searchBox;
    private EditBox profileNameBox;
    private Button standPrevBtn;
    private Button standCycleBtn;
    private Button standNextBtn;
    private Button standResetBtn;
    private Button scrollUpBtn;
    private Button scrollDownBtn;
    private Button equipSelectedBtn;
    private Button skinCycleBtn;

    private int panelLeft, panelTop, panelW, panelH;
    private int leftColX, leftColW, leftRowStartY, slotPitch, slotH;
    private int listX, listW, tabBarY, contentTop, contentBottom;
    private int catBarY, presetBarY, listY, listBottom;
    private PillRect footerSynergyBadge;
    private PillRect flightTogglePill;
    private PillRect safeBaseTogglePill;

    private @Nullable OriginSkillCatalog.SkillEntry hoveredSkill;
    private @Nullable String statusMessage;
    private long statusUntilMs = 0L;

    public OriginArsenalScreen(@Nullable Screen parent) {
        super(Component.translatable("jcraft.origin.arsenal.title"));
        this.parent = parent;
        loadFromClientPlayer();
    }

    /**
     * Must NOT pause singleplayer server so C2S bind/chroma/profile packets apply immediately while open.
     */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void loadFromClientPlayer() {
        localLoadout.clear();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
            for (MoveClass slot : MoveClass.values()) {
                String id = comp.getOriginSlot(slot);
                localLoadout.put(slot, id != null && !id.isEmpty() ? id : OriginSkillCatalog.getDefaultId(slot));
            }
            applyRgbFields(comp.getOriginGlowRgb());
            for (int i = 0; i < OriginProfile.MAX_PROFILES; i++) {
                OriginProfile prof = comp.getOriginProfile(i);
                if (prof != null) {
                    profileDraftNames[i] = prof.name();
                }
            }
            lastSeenLoadoutVersion = comp.getOriginLoadoutVersion();
        } else {
            for (MoveClass slot : MoveClass.values()) {
                localLoadout.put(slot, OriginSkillCatalog.getDefaultId(slot));
            }
        }
        Map<MoveClass, String> pendingPreview = OriginPendingLoadoutManager.getPendingLoadoutPreview();
        if (pendingPreview != null) {
            localLoadout.putAll(pendingPreview);
        }
        recomputeSynergies();
    }

    private void applyRgbFields(int glowRgb) {
        if (glowRgb >= 0) {
            chromaEnabled = true;
            chromaR = (glowRgb >> 16) & 0xFF;
            chromaG = (glowRgb >> 8) & 0xFF;
            chromaB = glowRgb & 0xFF;
        } else {
            chromaEnabled = false;
            int skin = getCurrentSkin();
            int fallback = switch (skin) {
                case 1 -> 0xF5243D;
                case 2 -> 0x24DBFF;
                case 3 -> 0xFFCC29;
                case 4 -> 0xDCE6FF;
                case 5 -> 0xFFD638;
                default -> 0xA828FF;
            };
            chromaR = (fallback >> 16) & 0xFF;
            chromaG = (fallback >> 8) & 0xFF;
            chromaB = fallback & 0xFF;
        }
    }

    private int getCurrentPackedRgb() {
        return ((chromaR & 0xFF) << 16) | ((chromaG & 0xFF) << 8) | (chromaB & 0xFF);
    }

    private int getCurrentSkin() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null ? JComponentPlatformUtils.getStandComponent(player).getSkin() : 0;
    }

    private void recomputeSynergies() {
        boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        List<OriginSkillCatalog.SkillEntry> resolvedList = new ArrayList<>(MoveClass.values().length);
        for (MoveClass slot : MoveClass.values()) {
            OriginSkillCatalog.SkillEntry entry = OriginSkillCatalog.resolveForSlot(slot, localLoadout.get(slot), freeBinds);
            if (entry != null) {
                resolvedList.add(entry);
            }
        }
        cachedSynergies = OriginSynergy.evaluate(resolvedList);
    }

    private void ensurePreviewEntity() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (previewOrigin == null || previewOrigin.level() != mc.level) {
            previewOrigin = new OriginEntity(mc.level);
            previewOrigin.setId(PREVIEW_ENTITY_ID);
            previewOrigin.setUiPreview(true);
            previewOrigin.setPlaySummonAnim(false);
            previewOrigin.tickCount = 40;
            previewOrigin.setStateNoReset(OriginEntity.State.IDLE);
        }
    }

    @Override
    public void tick() {
        super.tick();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
            if (comp.getOriginLoadoutVersion() != lastSeenLoadoutVersion) {
                loadFromClientPlayer();
                updateSkinButtonLabel();
            }
        }
        if (previewOrigin != null) {
            previewOrigin.tickCount++;
            if (previewOrigin.isPlaySummonAnim() && previewOrigin.tickCount > 24) {
                previewOrigin.setPlaySummonAnim(false);
                previewOrigin.setStateNoReset(OriginEntity.State.IDLE);
                previewAnimState = OriginEntity.State.IDLE;
            } else if (!previewOrigin.isPlaySummonAnim() && previewAnimTicks > 0) {
                previewAnimTicks--;
                if (previewAnimTicks <= 0) {
                    previewAnimState = OriginEntity.State.IDLE;
                    previewOrigin.setStateNoReset(OriginEntity.State.IDLE);
                }
            }
        }
        if (activeTab == TAB_STUDIO && autoSpin && !draggingPreview) {
            previewYawDeg = (previewYawDeg + 1.6f) % 360.0f;
        }
    }

    private void rebuildFiltersAndCatalog() {
        boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        List<OriginSkillCatalog.SkillEntry> slotPool = OriginSkillCatalog.getSkillsForSlot(selectedSlot, freeBinds);

        Set<StandType> seen = new LinkedHashSet<>();
        for (OriginSkillCatalog.SkillEntry entry : slotPool) {
            seen.add(entry.standType());
        }
        availableStands.clear();
        availableStands.addAll(seen);
        if (standFilterIdx >= availableStands.size()) {
            standFilterIdx = -1;
        }
        StandType standFilter = (standFilterIdx >= 0 && standFilterIdx < availableStands.size())
                ? availableStands.get(standFilterIdx)
                : null;

        String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);
        filteredSkills.clear();
        for (OriginSkillCatalog.SkillEntry entry : slotPool) {
            if (standFilter != null && entry.standType() != standFilter) {
                continue;
            }
            if (selectedCategory != OriginSkillCatalog.SkillCategory.ALL && entry.category() != selectedCategory) {
                continue;
            }
            if (!q.isEmpty()) {
                String moveName = entry.templateMove().getName().getString().toLowerCase(Locale.ROOT);
                String standName = entry.standType().getData().getInfo().getName().getString().toLowerCase(Locale.ROOT);
                String moveDesc = entry.templateMove().getDescription().getString().toLowerCase(Locale.ROOT);
                if (!moveName.contains(q) && !standName.contains(q) && !moveDesc.contains(q)) {
                    continue;
                }
            }
            filteredSkills.add(entry);
        }
        StandType originType = JStandTypeRegistry.ORIGIN.get();
        filteredSkills.sort(java.util.Comparator
                .comparing((OriginSkillCatalog.SkillEntry e) -> e.sourceSlot() != selectedSlot)
                .thenComparing(e -> e.standType() == originType)
                .thenComparing(e -> e.standId().toString())
                .thenComparing(e -> e.sourceSlot().ordinal()));
        selectedSkillIdx = filteredSkills.isEmpty() ? 0 : Mth.clamp(selectedSkillIdx, 0, filteredSkills.size() - 1);
        scrollPixels = Mth.clamp(scrollPixels, 0, getMaxScroll());
        if (equipSelectedBtn != null) {
            equipSelectedBtn.active = (activeTab == TAB_SKILLS) && !filteredSkills.isEmpty();
        }
        updateStandFilterLabels();
    }

    private void updateStandFilterLabels() {
        if (standCycleBtn != null) {
            String rawStandLabel = standFilterIdx >= 0 && standFilterIdx < availableStands.size()
                    ? availableStands.get(standFilterIdx).getData().getInfo().getName().getString()
                    : Component.translatable("jcraft.origin.arsenal.all_stands").getString();
            standCycleBtn.setMessage(Component.literal(OriginArsenalUi.fitText(this.font, rawStandLabel, standCycleBtn.getWidth() - 6)));
        }
        if (standResetBtn != null) {
            standResetBtn.active = (activeTab == TAB_SKILLS) && standFilterIdx >= 0;
        }
    }

    private void updateTabWidgetVisibility() {
        boolean isSkills = (activeTab == TAB_SKILLS);
        if (searchBox != null) {
            searchBox.visible = isSkills;
            searchBox.active = isSkills;
            if (!isSkills) {
                searchBox.setFocused(false);
            }
        }
        if (standPrevBtn != null) {
            standPrevBtn.visible = isSkills;
            standPrevBtn.active = isSkills;
        }
        if (standCycleBtn != null) {
            standCycleBtn.visible = isSkills;
            standCycleBtn.active = isSkills;
        }
        if (standNextBtn != null) {
            standNextBtn.visible = isSkills;
            standNextBtn.active = isSkills;
        }
        if (standResetBtn != null) {
            standResetBtn.visible = isSkills;
            standResetBtn.active = isSkills && standFilterIdx >= 0;
        }
        if (scrollUpBtn != null) {
            scrollUpBtn.visible = isSkills;
            scrollUpBtn.active = isSkills;
        }
        if (scrollDownBtn != null) {
            scrollDownBtn.visible = isSkills;
            scrollDownBtn.active = isSkills;
        }
        if (equipSelectedBtn != null) {
            equipSelectedBtn.visible = isSkills;
            equipSelectedBtn.active = isSkills && !filteredSkills.isEmpty();
        }
        if (profileNameBox != null) {
            boolean showRename = (activeTab == TAB_PROFILES && editingProfileIdx >= 0);
            profileNameBox.visible = showRename;
            profileNameBox.active = showRename;
            if (!showRename) {
                profileNameBox.setFocused(false);
            }
        }
    }

    @Override
    protected void init() {
        this.clearWidgets();
        this.panelW = Math.min(600, this.width - 8);
        this.panelH = Math.min(312, this.height - 8);
        this.panelLeft = (this.width - this.panelW) / 2;
        this.panelTop = (this.height - this.panelH) / 2;

        int footerY = this.panelTop + this.panelH - 19;
        this.leftColX = this.panelLeft + 6;
        this.leftColW = Mth.clamp((int) (this.panelW * 0.30f), 94, 172);
        this.leftRowStartY = this.panelTop + 29;
        this.slotPitch = Math.max(14, Math.min(22, (footerY - this.leftRowStartY - 3) / MoveClass.values().length));
        this.slotH = Math.max(12, this.slotPitch - 2);

        int toggleGap = 3;
        int flightW = (this.leftColW - toggleGap) / 2;
        this.flightTogglePill = new PillRect(this.leftColX, footerY, flightW, 15, this::toggleOriginFlight);
        this.safeBaseTogglePill = new PillRect(
                this.leftColX + flightW + toggleGap, footerY,
                this.leftColW - flightW - toggleGap, 15, this::toggleOriginSafeBase);

        this.listX = this.leftColX + this.leftColW + 8;
        this.listW = Math.max(120, this.panelLeft + this.panelW - 6 - this.listX);

        this.tabBarY = this.panelTop + 20;
        this.contentTop = this.tabBarY + 17;
        this.contentBottom = this.panelTop + this.panelH - 35;

        // Tab 0 Toolbar Row 1: allocate proportional widths so controls never overlap on GUI Scale 3-4
        int bar1Y = this.contentTop;
        int arrowW = this.listW < 230 ? 12 : 14;
        int clearW = arrowW;
        int fixedBtnsW = arrowW * 2 + clearW + 8;
        int searchW = Mth.clamp((int) (this.listW * 0.38f), 46, 126);
        int standNameW = this.listW - searchW - fixedBtnsW;
        if (standNameW < 34) {
            standNameW = 34;
            searchW = Math.max(36, this.listW - standNameW - fixedBtnsW);
        }

        String prevQuery = this.searchQuery;
        this.searchBox = new EditBox(this.font, this.listX, bar1Y, searchW, 14,
                Component.translatable("jcraft.origin.arsenal.search_hint"));
        this.searchBox.setMaxLength(48);
        this.searchBox.setValue(prevQuery);
        this.searchBox.setTextColor(0xFFF3E8FF);
        this.searchBox.setResponder(s -> {
            if (!s.equals(this.searchQuery)) {
                this.searchQuery = s;
                this.scrollPixels = 0;
                rebuildFiltersAndCatalog();
            }
        });
        this.addRenderableWidget(this.searchBox);

        this.profileNameBox = new EditBox(this.font, this.listX, this.contentTop, 80, 11, Component.empty());
        this.profileNameBox.setMaxLength(OriginProfile.MAX_NAME_LENGTH);
        this.profileNameBox.setTextColor(0xFFFDE68A);
        this.profileNameBox.setBordered(true);
        this.profileNameBox.visible = false;
        this.profileNameBox.active = false;
        this.addRenderableWidget(this.profileNameBox);

        int standBtnStart = this.listX + searchW + 4;
        this.standPrevBtn = this.addRenderableWidget(Button.builder(Component.literal("◀"), b -> cycleStandFilter(-1))
                .bounds(standBtnStart, bar1Y, arrowW, 14).build());
        this.standCycleBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> cycleStandFilter(1))
                .bounds(standBtnStart + arrowW + 2, bar1Y, standNameW, 14).build());
        this.standNextBtn = this.addRenderableWidget(Button.builder(Component.literal("▶"), b -> cycleStandFilter(1))
                .bounds(standBtnStart + arrowW + 2 + standNameW + 2, bar1Y, arrowW, 14).build());
        this.standResetBtn = this.addRenderableWidget(Button.builder(Component.literal("✕"), b -> {
            standFilterIdx = -1;
            scrollPixels = 0;
            rebuildFiltersAndCatalog();
        }).bounds(this.listX + this.listW - clearW, bar1Y, clearW, 14).build());

        this.catBarY = bar1Y + 16;
        this.presetBarY = this.catBarY + 14;
        this.listY = this.presetBarY + 15;
        this.listBottom = Math.max(this.listY + 28, this.contentBottom - 2);

        // Footer controls: bounded strictly within [listX, listX + listW] for all GUI scales
        int footArrowW = this.listW < 230 ? 15 : 18;
        this.scrollUpBtn = this.addRenderableWidget(Button.builder(Component.literal("▲"), b -> moveSkillCursor(-1))
                .bounds(this.listX, footerY, footArrowW, 15).build());
        this.scrollDownBtn = this.addRenderableWidget(Button.builder(Component.literal("▼"), b -> moveSkillCursor(1))
                .bounds(this.listX + footArrowW + 2, footerY, footArrowW, 15).build());

        int doneW = this.listW < 230 ? 38 : 48;
        int doneX = this.listX + this.listW - doneW;
        int equipBtnW = Mth.clamp((this.listW - footArrowW * 2 - doneW - 14) / 3, 38, 64);
        this.equipSelectedBtn = this.addRenderableWidget(Button.builder(
                        Component.translatable("jcraft.origin.arsenal.equip_action"),
                        b -> equipHighlightedSkill())
                .bounds(this.listX + footArrowW * 2 + 4, footerY, equipBtnW, 15).build());

        int skinBtnW = Mth.clamp((this.listW - footArrowW * 2 - equipBtnW - doneW - 16), 44, 92);
        int skinBtnX = doneX - skinBtnW - 3;
        this.skinCycleBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> cycleOriginSkin(1))
                .bounds(skinBtnX, footerY, skinBtnW, 15).build());
        updateSkinButtonLabel();
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(doneX, footerY, doneW, 15).build());

        updateFooterBadgeBounds();
        rebuildAllTabLayouts();
        rebuildFiltersAndCatalog();
        this.scrollPixels = Mth.clamp(this.scrollPixels, 0, getMaxScroll());
        updateTabWidgetVisibility();
    }

    private void rebuildAllTabLayouts() {
        tabPills.clear();
        int tabGap = 3;
        int tabW = Math.max(32, (this.listW - tabGap * 2) / 3);
        for (int t = 0; t < 3; t++) {
            final int tabIdx = t;
            int tx = this.listX + t * (tabW + tabGap);
            tabPills.add(new PillRect(tx, this.tabBarY, tabW, 14, () -> selectTab(tabIdx)));
        }

        skillsTabView.rebuildLayout(
                this.listX, this.listW, this.catBarY, this.presetBarY,
                cat -> {
                    selectedCategory = cat;
                    scrollPixels = 0;
                    rebuildFiltersAndCatalog();
                    playUiClick();
                },
                this::applyPreset,
                this::resetDefault);

        studioTabView.rebuildLayout(
                this.listX, this.listW, this.contentTop, this.contentBottom,
                this::cycleOriginSkin,
                () -> {
                    autoSpin = !autoSpin;
                    playUiClick();
                },
                this::triggerStudioSummonPreview,
                () -> {
                    chromaEnabled = !chromaEnabled;
                    commitChromaRgb(chromaEnabled ? getCurrentPackedRgb() : -1);
                    playUiClick();
                },
                swRgb -> {
                    applyRgbFields(swRgb);
                    chromaEnabled = true;
                    commitChromaRgb(swRgb);
                    playBindSound();
                },
                () -> {
                    commitChromaRgb(-1);
                    applyRgbFields(-1);
                    playUiClick();
                },
                this::playStudioPreviewAnim);

        profilesTabView.rebuildLayout(
                this.listX, this.listW, this.contentTop, this.contentBottom,
                this::toggleProfileRename,
                this::loadProfile,
                this::saveProfile,
                this::clearProfile,
                this::copyBuildCode,
                this::pasteBuildCode);
    }

    private void triggerStudioSummonPreview() {
        ensurePreviewEntity();
        float summonPitch = 1.0F;
        if (previewOrigin != null) {
            previewAnimState = OriginEntity.State.IDLE;
            previewAnimTicks = 0;
            previewOrigin.tickCount = 1;
            previewOrigin.setPlaySummonAnim(true);
            summonPitch = switch (previewOrigin.getSkin()) {
                case 1 -> 0.86F;
                case 2 -> 1.15F;
                case 3 -> 0.94F;
                case 4 -> 0.64F;
                case 5 -> 1.26F;
                default -> 1.0F;
            };
        }
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(JSoundRegistry.ORIGIN_SUMMON.get(), summonPitch, 0.85F));
    }

    private void updateFooterBadgeBounds() {
        int skinBtnX = this.skinCycleBtn != null ? this.skinCycleBtn.getX() : (this.panelLeft + this.panelW - 100);
        int badgeX = (activeTab == TAB_SKILLS && this.equipSelectedBtn != null)
                ? (this.equipSelectedBtn.getX() + this.equipSelectedBtn.getWidth() + 3)
                : this.listX;
        int badgeW = skinBtnX - badgeX - 3;
        this.footerSynergyBadge = badgeW >= 24
                ? new PillRect(badgeX, this.panelTop + this.panelH - 19, badgeW, 15, () -> selectTab(TAB_PROFILES))
                : null;
    }

    private void moveSkillCursor(int delta) {
        if (activeTab != TAB_SKILLS || filteredSkills.isEmpty()) {
            return;
        }
        selectedSkillIdx = Math.floorMod(selectedSkillIdx + delta, filteredSkills.size());
        ensureSkillCursorVisible();
        playUiClick();
    }

    private void ensureSkillCursorVisible() {
        if (filteredSkills.isEmpty()) {
            selectedSkillIdx = 0;
            return;
        }
        selectedSkillIdx = Mth.clamp(selectedSkillIdx, 0, filteredSkills.size() - 1);
        int pitch = ROW_H + ROW_GAP;
        int rowTop = selectedSkillIdx * pitch;
        int rowBot = rowTop + ROW_H;
        int viewH = Math.max(1, listBottom - listY);
        if (rowTop < scrollPixels) {
            scrollPixels = rowTop;
        } else if (rowBot > scrollPixels + viewH) {
            scrollPixels = rowBot - viewH;
        }
        scrollPixels = Mth.clamp(scrollPixels, 0, getMaxScroll());
    }

    private void equipHighlightedSkill() {
        if (activeTab != TAB_SKILLS || filteredSkills.isEmpty()) {
            return;
        }
        selectedSkillIdx = Mth.clamp(selectedSkillIdx, 0, filteredSkills.size() - 1);
        assignSkillToSelectedSlot(filteredSkills.get(selectedSkillIdx));
    }

    public void selectTab(int tab) {
        int clamped = Mth.clamp(tab, TAB_SKILLS, TAB_PROFILES);
        if (this.activeTab != clamped) {
            if (this.activeTab == TAB_PROFILES && editingProfileIdx >= 0) {
                commitProfileNameEdit();
            }
            this.activeTab = clamped;
            if (this.activeTab == TAB_STUDIO) {
                ensurePreviewEntity();
            }
            updateFooterBadgeBounds();
            updateTabWidgetVisibility();
        }
    }

    private void playStudioPreviewAnim(OriginEntity.State state, int durationTicks) {
        ensurePreviewEntity();
        if (previewOrigin != null) {
            previewOrigin.setPlaySummonAnim(false);
            String previewBorrowed = "";
            MoveClass previewSlot = switch (state) {
                case HEAVY -> MoveClass.HEAVY;
                case TIME_STOP, ULTIMATE -> MoveClass.ULTIMATE;
                case GRAB, SPECIAL3 -> MoveClass.SPECIAL3;
                default -> null;
            };
            if (previewSlot != null) {
                String equippedId = localLoadout.getOrDefault(previewSlot, OriginSkillCatalog.getDefaultId(previewSlot));
                OriginSkillCatalog.SkillEntry entry = OriginSkillCatalog.resolveForSlot(
                        previewSlot, equippedId, JServerConfig.ORIGIN_FREE_BINDS.getValue());
                if (entry != null) {
                    OriginSkillCatalog.BorrowedAnimSpec spec = OriginSkillCatalog.extractBorrowedAnim(
                            entry.standId(), entry.sourceEntry().getAnimState(), entry.templateMove());
                    if (spec != null) {
                        previewBorrowed = spec.encode();
                    }
                }
            }
            previewOrigin.setBorrowedAnim(previewBorrowed);
            previewOrigin.setState(state);
            previewAnimState = state;
            previewAnimTicks = durationTicks;
        }
        var previewSound = switch (state) {
            case BARRAGE -> JSoundRegistry.ORIGIN_BARRAGE.get();
            case HEAVY -> JSoundRegistry.ORIGIN_HEAVY.get();
            case TIME_STOP, ULTIMATE -> JSoundRegistry.ORIGIN_ULT.get();
            case GRAB, SPECIAL3 -> JSoundRegistry.ORIGIN_GRAB.get();
            case COUNTER -> JSoundRegistry.ORIGIN_COUNTER.get();
            case SPECIAL1 -> JSoundRegistry.ORIGIN_SPECIAL1.get();
            case SPECIAL2 -> JSoundRegistry.ORIGIN_SPECIAL2.get();
            case LIGHT, LIGHT_FOLLOWUP, UPPERCUT -> JSoundRegistry.ORIGIN_LIGHT.get();
            default -> null;
        };
        if (previewSound != null) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(previewSound, 1.0F, 0.85F));
        } else {
            playUiClick();
        }
    }

    private void toggleProfileRename(int idx, int cardX, int cardY, int cardW) {
        if (editingProfileIdx == idx) {
            commitProfileNameEdit();
            return;
        }
        if (editingProfileIdx >= 0) {
            commitProfileNameEdit();
        }
        editingProfileIdx = idx;
        LocalPlayer player = Minecraft.getInstance().player;
        CommonStandComponent comp = player != null ? JComponentPlatformUtils.getStandComponent(player) : null;
        OriginProfile existing = comp != null ? comp.getOriginProfile(idx) : null;
        String startName = existing != null ? existing.name() : profileDraftNames[idx];
        if (profileNameBox != null) {
            profileNameBox.setX(cardX + 3);
            profileNameBox.setY(cardY + 1);
            profileNameBox.setWidth(Math.max(36, cardW - 19));
            profileNameBox.setHeight(11);
            profileNameBox.setValue(startName);
            profileNameBox.moveCursorToEnd(false);
            profileNameBox.visible = true;
            profileNameBox.active = true;
            this.setFocused(profileNameBox);
            profileNameBox.setFocused(true);
        }
        playUiClick();
    }

    private void commitProfileNameEdit() {
        int idx = editingProfileIdx;
        editingProfileIdx = -1;
        if (profileNameBox != null) {
            String raw = profileNameBox.getValue();
            profileNameBox.visible = false;
            profileNameBox.active = false;
            profileNameBox.setFocused(false);
            if (idx >= 0 && idx < OriginProfile.MAX_PROFILES) {
                String cleanName = OriginProfile.sanitizeName(raw, OriginProfile.defaultNameForSlot(idx));
                profileDraftNames[idx] = cleanName;
                LocalPlayer player = Minecraft.getInstance().player;
                if (player != null) {
                    CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
                    OriginProfile existing = comp.getOriginProfile(idx);
                    if (existing != null) {
                        comp.setOriginProfile(idx, new OriginProfile(cleanName, existing.slots(), existing.skin(), existing.customGlowRgb()));
                        OriginLoadoutPacket.sendRenameProfile(idx, cleanName);
                        showStatus("✓ " + Component.translatable("jcraft.origin.profile.renamed", cleanName).getString());
                    }
                }
            }
        }
        playUiClick();
    }

    private void cancelProfileNameEdit() {
        editingProfileIdx = -1;
        if (profileNameBox != null) {
            profileNameBox.visible = false;
            profileNameBox.active = false;
            profileNameBox.setFocused(false);
        }
        playUiClick();
    }

    private @Nullable OriginPendingLoadoutManager.LockInfo getClientLockInfo() {
        return OriginPendingLoadoutManager.getDetailedLockStatus(Minecraft.getInstance().player);
    }

    private @Nullable String getClientLoadoutLockReason() {
        OriginPendingLoadoutManager.LockInfo info = getClientLockInfo();
        return info != null ? info.detailMessage() : null;
    }

    private void copyBuildCode() {
        OriginProfile current = new OriginProfile(
                "Build",
                localLoadout,
                getCurrentSkin(),
                chromaEnabled ? getCurrentPackedRgb() : -1
        );
        String code = OriginProfile.encodeBuildCode(current);
        Minecraft.getInstance().keyboardHandler.setClipboard(code);
        playBindSound();
        showStatus("✦ " + Component.translatable("jcraft.origin.profile.code_copied").getString());
    }

    private void pasteBuildCode() {
        OriginPendingLoadoutManager.LockInfo lock = getClientLockInfo();
        String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
        OriginProfile decoded = OriginProfile.decodeBuildCode(clip);
        if (decoded == null) {
            showStatus("⚠ " + Component.translatable("jcraft.origin.profile.code_invalid").getString());
            playUiClick();
            return;
        }
        boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        int maxUlts = OriginSkillCatalog.getEffectiveMaxUltimates();
        EnumMap<MoveClass, OriginSkillCatalog.SkillEntry> sanitized =
                OriginSkillCatalog.sanitizeLoadout(decoded.slots(), freeBinds, maxUlts);
        EnumMap<MoveClass, String> cleanMap = new EnumMap<>(MoveClass.class);
        for (Map.Entry<MoveClass, OriginSkillCatalog.SkillEntry> e : sanitized.entrySet()) {
            localLoadout.put(e.getKey(), e.getValue().id());
            cleanMap.put(e.getKey(), e.getValue().id());
        }
        int skinCount = JStandTypeRegistry.ORIGIN.get().getData().getInfo().getSkinCount();
        int safeSkin = Mth.clamp(decoded.skin(), 0, Math.max(0, skinCount - 1));
        OriginProfile cleanProfile = new OriginProfile("Imported Build", cleanMap, safeSkin, decoded.customGlowRgb());
        applyRgbFields(decoded.customGlowRgb());
        recomputeSynergies();
        if (lock != null) {
            String label = Component.translatable("jcraft.origin.profile.code_imported").getString();
            OriginPendingLoadoutManager.queueImportBuild(cleanProfile, label);
            playUiClick();
            showStatus("⏳ " + Component.translatable("jcraft.origin.arsenal.pending_status", label, lock.shortWaitLabel()).getString());
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
            comp.setOriginLoadout(cleanMap);
            comp.setOriginGlowRgb(decoded.customGlowRgb());
            comp.setSkin(safeSkin);
            lastSeenLoadoutVersion = comp.getOriginLoadoutVersion();
            if (JUtils.getStand(player) instanceof OriginEntity origin) {
                origin.setSkin(safeSkin);
                origin.rebuildLoadoutFromUser(comp);
            }
        }
        updateSkinButtonLabel();
        OriginLoadoutPacket.sendImportBuild(cleanProfile);
        OriginPendingLoadoutManager.clear();
        playBindSound();
        showStatus("✓ " + Component.translatable("jcraft.origin.profile.code_imported").getString());
    }

    private void commitChromaRgb(int rgb) {
        int clean = rgb < 0 ? -1 : (rgb & 0xFFFFFF);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
            comp.setOriginGlowRgb(clean);
            if (JUtils.getStand(player) instanceof OriginEntity origin) {
                origin.setCustomGlowRgb(clean);
            }
        }
        OriginLoadoutPacket.sendSetChroma(clean);
        if (clean < 0) {
            showStatus("✓ " + Component.translatable("jcraft.origin.chroma.reset_done").getString());
        } else {
            showStatus("✦ " + Component.translatable("jcraft.origin.chroma.applied",
                    String.format(Locale.ROOT, "#%06X", clean)).getString());
        }
    }

    private void saveProfile(int slotIdx) {
        String cleanName = OriginProfile.sanitizeName(profileDraftNames[slotIdx], OriginProfile.defaultNameForSlot(slotIdx));
        profileDraftNames[slotIdx] = cleanName;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            JComponentPlatformUtils.getStandComponent(player).saveOriginProfile(slotIdx, cleanName);
        }
        OriginLoadoutPacket.sendSaveProfile(slotIdx, cleanName);
        playBindSound();
        showStatus("✓ " + Component.translatable("jcraft.origin.profile.saved", cleanName).getString());
    }

    private void loadProfile(int slotIdx) {
        OriginPendingLoadoutManager.LockInfo lock = getClientLockInfo();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
        OriginProfile prof = comp.getOriginProfile(slotIdx);
        if (prof == null) {
            playUiClick();
            return;
        }
        boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        int maxUlts = OriginSkillCatalog.getEffectiveMaxUltimates();
        EnumMap<MoveClass, OriginSkillCatalog.SkillEntry> sanitized =
                OriginSkillCatalog.sanitizeLoadout(prof.slots(), freeBinds, maxUlts);
        EnumMap<MoveClass, String> cleanMap = new EnumMap<>(MoveClass.class);
        for (Map.Entry<MoveClass, OriginSkillCatalog.SkillEntry> e : sanitized.entrySet()) {
            localLoadout.put(e.getKey(), e.getValue().id());
            cleanMap.put(e.getKey(), e.getValue().id());
        }
        applyRgbFields(prof.customGlowRgb());
        recomputeSynergies();
        if (lock != null) {
            OriginPendingLoadoutManager.queueLoadProfile(slotIdx, prof.name(), cleanMap);
            playUiClick();
            showStatus("⏳ " + Component.translatable("jcraft.origin.arsenal.pending_status", prof.name(), lock.shortWaitLabel()).getString());
            return;
        }
        comp.setOriginLoadout(cleanMap);
        comp.setOriginGlowRgb(prof.customGlowRgb());
        int skinCount = JStandTypeRegistry.ORIGIN.get().getData().getInfo().getSkinCount();
        int safeSkin = Mth.clamp(prof.skin(), 0, Math.max(0, skinCount - 1));
        comp.setSkin(safeSkin);
        lastSeenLoadoutVersion = comp.getOriginLoadoutVersion();
        if (JUtils.getStand(player) instanceof OriginEntity origin) {
            origin.setSkin(safeSkin);
            origin.rebuildLoadoutFromUser(comp);
        }
        updateSkinButtonLabel();
        OriginLoadoutPacket.sendLoadProfile(slotIdx);
        OriginPendingLoadoutManager.clear();
        playBindSound();
        showStatus("✓ " + Component.translatable("jcraft.origin.profile.loaded", prof.name()).getString());
    }

    private void clearProfile(int slotIdx) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            JComponentPlatformUtils.getStandComponent(player).clearOriginProfile(slotIdx);
        }
        OriginLoadoutPacket.sendClearProfile(slotIdx);
        playUiClick();
        showStatus("✓ " + Component.translatable("jcraft.origin.profile.cleared", slotIdx + 1).getString());
    }

    private void cycleOriginSkin(int delta) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
        var info = JStandTypeRegistry.ORIGIN.get().getData().getInfo();
        int count = Math.max(1, info.getSkinCount());
        int nextSkin = Math.floorMod(comp.getSkin() + delta, count);
        comp.setSkin(nextSkin);
        if (JUtils.getStand(player) instanceof OriginEntity origin) {
            origin.setSkin(nextSkin);
        }
        if (!chromaEnabled) {
            applyRgbFields(-1);
        }
        RadialMenuActionPacket.sendSkin(nextSkin);
        updateSkinButtonLabel();
        showStatus("✦ Skin ➜ " + getOriginSkinLabel(nextSkin));
        playUiClick();
    }

    private String getOriginSkinLabel(int skin) {
        var info = JStandTypeRegistry.ORIGIN.get().getData().getInfo();
        if (skin <= 0 || skin - 1 >= info.getSkinNames().size()) {
            return "Default";
        }
        return info.getSkinNames().get(skin - 1).getString();
    }

    private void updateSkinButtonLabel() {
        if (this.skinCycleBtn == null) return;
        String text = "Skin: " + getOriginSkinLabel(getCurrentSkin());
        this.skinCycleBtn.setMessage(Component.literal(OriginArsenalUi.fitText(this.font, text, this.skinCycleBtn.getWidth() - 6)));
    }

    private void cycleStandFilter(int delta) {
        if (availableStands.isEmpty()) {
            standFilterIdx = -1;
            updateStandFilterLabels();
            return;
        }
        int total = availableStands.size() + 1;
        int cur = standFilterIdx + 1;
        int next = Math.floorMod(cur + delta, total);
        standFilterIdx = next - 1;
        scrollPixels = 0;
        rebuildFiltersAndCatalog();
        playUiClick();
    }

    private void applyPreset(OriginSkillCatalog.LoadoutPreset preset) {
        OriginPendingLoadoutManager.LockInfo lock = getClientLockInfo();
        boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        int maxUlts = OriginSkillCatalog.getEffectiveMaxUltimates();
        EnumMap<MoveClass, OriginSkillCatalog.SkillEntry> sanitized =
                OriginSkillCatalog.sanitizeLoadout(preset.slots(), freeBinds, maxUlts);
        EnumMap<MoveClass, String> nextMap = new EnumMap<>(MoveClass.class);
        for (Map.Entry<MoveClass, OriginSkillCatalog.SkillEntry> e : sanitized.entrySet()) {
            localLoadout.put(e.getKey(), e.getValue().id());
            nextMap.put(e.getKey(), e.getValue().id());
        }
        recomputeSynergies();
        String presetLabel = Component.translatable(preset.titleKey()).getString();
        if (lock != null) {
            OriginPendingLoadoutManager.queueApplyPreset(preset.id(), presetLabel, nextMap);
            playUiClick();
            showStatus("⏳ " + Component.translatable("jcraft.origin.arsenal.pending_status", presetLabel, lock.shortWaitLabel()).getString());
            return;
        }
        syncClientPlayerOptimistically(nextMap, false, null, null);
        OriginLoadoutPacket.sendApplyPreset(preset.id());
        OriginPendingLoadoutManager.clear();
        playBindSound();
        showStatus("✓ " + Component.translatable("jcraft.origin.arsenal.preset_applied", presetLabel).getString());
    }

    private void resetDefault() {
        OriginPendingLoadoutManager.LockInfo lock = getClientLockInfo();
        for (MoveClass slot : MoveClass.values()) {
            localLoadout.put(slot, OriginSkillCatalog.getDefaultId(slot));
        }
        recomputeSynergies();
        String resetLabel = Component.translatable("jcraft.origin.arsenal.reset").getString();
        if (lock != null) {
            OriginPendingLoadoutManager.queueResetDefault(resetLabel);
            playUiClick();
            showStatus("⏳ " + Component.translatable("jcraft.origin.arsenal.pending_status", resetLabel, lock.shortWaitLabel()).getString());
            return;
        }
        syncClientPlayerOptimistically(null, true, null, null);
        OriginLoadoutPacket.sendResetDefault();
        OriginPendingLoadoutManager.clear();
        playBindSound();
        showStatus("✓ " + Component.translatable("jcraft.origin.arsenal.reset_done").getString());
    }

    private void resetSingleSlot(MoveClass slot) {
        selectedSlot = slot;
        OriginSkillCatalog.SkillEntry defEntry = OriginSkillCatalog.getById(OriginSkillCatalog.getDefaultId(slot));
        if (defEntry != null) {
            assignSkillToSelectedSlot(defEntry);
        }
    }

    private void assignSkillToSelectedSlot(OriginSkillCatalog.SkillEntry entry) {
        OriginPendingLoadoutManager.LockInfo lock = getClientLockInfo();
        boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        int maxUlts = OriginSkillCatalog.getEffectiveMaxUltimates();

        MoveClass prevOwner = OriginSkillCatalog.findSlotContaining(localLoadout, selectedSlot, entry.id());
        if (prevOwner != null) {
            String displacedId = localLoadout.getOrDefault(selectedSlot, OriginSkillCatalog.getDefaultId(selectedSlot));
            OriginSkillCatalog.SkillEntry displacedEntry = OriginSkillCatalog.resolveForSlot(prevOwner, displacedId, freeBinds);
            String replacementForPrev = (displacedEntry != null && !displacedEntry.id().equals(entry.id()))
                    ? displacedEntry.id()
                    : OriginSkillCatalog.getDefaultId(prevOwner);
            localLoadout.put(prevOwner, replacementForPrev);
            localLoadout.put(selectedSlot, entry.id());
            EnumMap<MoveClass, String> copyMap = new EnumMap<>(localLoadout);
            recomputeSynergies();
            if (lock != null) {
                String label = "[" + selectedSlot.getFriendlyName().getString() + "] " + entry.templateMove().getName().getString();
                OriginPendingLoadoutManager.queueSyncAll(copyMap, label);
                playUiClick();
                showStatus("⏳ " + Component.translatable("jcraft.origin.arsenal.pending_status", label, lock.shortWaitLabel()).getString());
                return;
            }
            syncClientPlayerOptimistically(copyMap, false, null, null);
            OriginLoadoutPacket.sendSetSlot(selectedSlot, entry.id());
            OriginPendingLoadoutManager.clear();
            playBindSound();
            showStatus("⇄ " + selectedSlot.getFriendlyName().getString()
                    + " ⇄ " + prevOwner.getFriendlyName().getString()
                    + " — " + entry.templateMove().getName().getString());
            return;
        }

        if (maxUlts >= 0 && OriginSkillCatalog.isUltimateSkill(entry)
                && OriginSkillCatalog.countUltimatesExcluding(localLoadout, selectedSlot, freeBinds) >= maxUlts) {
            showStatus("⚠ " + Component.translatable("jcraft.origin.arsenal.max_ultimates", maxUlts).getString());
            playUiClick();
            return;
        }
        localLoadout.put(selectedSlot, entry.id());
        recomputeSynergies();
        if (lock != null) {
            String label = "[" + selectedSlot.getFriendlyName().getString() + "] " + entry.templateMove().getName().getString();
            OriginPendingLoadoutManager.queueSyncAll(localLoadout, label);
            playUiClick();
            showStatus("⏳ " + Component.translatable("jcraft.origin.arsenal.pending_status", label, lock.shortWaitLabel()).getString());
            return;
        }
        syncClientPlayerOptimistically(null, false, selectedSlot, entry.id());
        OriginLoadoutPacket.sendSetSlot(selectedSlot, entry.id());
        OriginPendingLoadoutManager.clear();
        playBindSound();
        showStatus("✓ " + selectedSlot.getFriendlyName().getString()
                + " ➜ " + entry.standType().getData().getInfo().getName().getString()
                + " — " + entry.templateMove().getName().getString());
    }

    private void syncClientPlayerOptimistically(
            @Nullable EnumMap<MoveClass, String> fullMap,
            boolean reset,
            @Nullable MoveClass singleSlot,
            @Nullable String singleId) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
        if (reset) {
            comp.clearOriginLoadout();
        } else if (fullMap != null) {
            comp.setOriginLoadout(fullMap);
        } else if (singleSlot != null) {
            comp.setOriginSlot(singleSlot, singleId);
        }
        this.lastSeenLoadoutVersion = comp.getOriginLoadoutVersion();
        if (JUtils.getStand(player) instanceof OriginEntity origin) {
            origin.rebuildLoadoutFromUser(comp);
        }
    }

    private void showStatus(String message) {
        this.statusMessage = message;
        this.statusUntilMs = System.currentTimeMillis() + 3500L;
    }

    private void toggleOriginFlight() {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean next = false;
        if (player != null) {
            CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
            next = !comp.isOriginSovereignFlight();
            comp.setOriginSovereignFlight(next);
            if (JUtils.getStand(player) instanceof OriginEntity origin) {
                origin.setSovereignFlight(next);
            }
        }
        OriginLoadoutPacket.sendToggleFlight();
        playUiClick();
        showStatus((next ? "✦ " : "• ") + Component.translatable(
                next ? "jcraft.origin.arsenal.flight_enabled" : "jcraft.origin.arsenal.flight_disabled").getString());
    }

    private void toggleOriginSafeBase() {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean next = false;
        if (player != null) {
            CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
            next = !comp.isOriginSafeBase();
            comp.setOriginSafeBase(next);
        }
        OriginLoadoutPacket.sendToggleSafeBase();
        playUiClick();
        showStatus((next ? "🛡 " : "• ") + Component.translatable(
                next ? "jcraft.origin.arsenal.safe_base_enabled" : "jcraft.origin.arsenal.safe_base_disabled").getString());
    }

    private static void playBindSound() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(JSoundRegistry.ORIGIN_BIND.get(), 1.0F));
    }

    private static void playUiClick() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private int getMaxScroll() {
        int totalH = filteredSkills.size() * (ROW_H + ROW_GAP);
        int viewH = Math.max(1, listBottom - listY);
        return Math.max(0, totalH - viewH);
    }

    private boolean scrollBy(int delta) {
        if (activeTab != TAB_SKILLS) {
            return false;
        }
        int max = getMaxScroll();
        int next = Mth.clamp(scrollPixels + delta, 0, max);
        if (next != scrollPixels) {
            scrollPixels = next;
            return true;
        }
        return false;
    }

    private void updateChromaChannelFromMouse(int channel, double mouseX) {
        ChromaBar bar = studioTabView.getChromaBar(channel);
        if (bar == null) {
            return;
        }
        float t = (float) Mth.clamp((mouseX - bar.x()) / Math.max(1.0, bar.w()), 0.0, 1.0);
        int val = Math.round(t * 255.0f);
        switch (channel) {
            case 0 -> chromaR = val;
            case 1 -> chromaG = val;
            case 2 -> chromaB = val;
            default -> {}
        }
        chromaEnabled = true;
        chromaDirtyOnRelease = true;
        LocalPlayer player = Minecraft.getInstance().player;
        int packed = getCurrentPackedRgb();
        if (player != null) {
            JComponentPlatformUtils.getStandComponent(player).setOriginGlowRgb(packed);
            if (JUtils.getStand(player) instanceof OriginEntity origin) {
                origin.setCustomGlowRgb(packed);
            }
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && scrollBy(scrollY > 0 ? -SCROLL_STEP : SCROLL_STEP)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private static String slotKeyBadge(MoveClass slot) {
        CooldownType ct = slot.getDefaultCooldownType();
        return ct != null ? JCraftAbilityHud.cooldownTypeToKeybind(ct, true) : slot.name();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();

        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            MoveClass[] slots = MoveClass.values();
            for (int i = 0; i < slots.length; i++) {
                int sy = leftRowStartY + i * slotPitch;
                if (mx >= leftColX && mx <= leftColX + leftColW && my >= sy && my <= sy + slotH) {
                    resetSingleSlot(slots[i]);
                    rebuildFiltersAndCatalog();
                    return true;
                }
            }
        }

        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (this.searchBox != null && !this.searchBox.isMouseOver(mx, my)) {
                this.searchBox.setFocused(false);
            }
            if (this.profileNameBox != null && this.profileNameBox.visible && this.profileNameBox.isMouseOver(mx, my)) {
                return super.mouseClicked(event, doubleClick);
            }

            for (PillRect tabPill : tabPills) {
                if (tabPill.contains(mx, my)) {
                    tabPill.action().run();
                    playUiClick();
                    return true;
                }
            }

            if (footerSynergyBadge != null && footerSynergyBadge.contains(mx, my)) {
                footerSynergyBadge.action().run();
                playUiClick();
                return true;
            }
            if (flightTogglePill != null && flightTogglePill.contains(mx, my)) {
                flightTogglePill.action().run();
                return true;
            }
            if (safeBaseTogglePill != null && safeBaseTogglePill.contains(mx, my)) {
                safeBaseTogglePill.action().run();
                return true;
            }

            MoveClass[] slots = MoveClass.values();
            for (int i = 0; i < slots.length; i++) {
                int sy = leftRowStartY + i * slotPitch;
                if (mx >= leftColX && mx <= leftColX + leftColW && my >= sy && my <= sy + slotH) {
                    selectedSlot = slots[i];
                    if (activeTab != TAB_SKILLS) {
                        selectTab(TAB_SKILLS);
                    }
                    selectedSkillIdx = 0;
                    scrollPixels = 0;
                    rebuildFiltersAndCatalog();
                    playUiClick();
                    showStatus("✦ " + Component.translatable("jcraft.origin.arsenal.editing_slot",
                            slotKeyBadge(slots[i]), slots[i].getFriendlyName().getString()).getString());
                    return true;
                }
            }

            if (activeTab == TAB_SKILLS) {
                if (skillsTabView.handleClick(mx, my)) {
                    return true;
                }
                if (mx >= listX && mx <= listX + listW && my >= listY && my <= listBottom) {
                    int relY = (int) (my - listY + scrollPixels);
                    int idx = relY / (ROW_H + ROW_GAP);
                    if (idx >= 0 && idx < filteredSkills.size()) {
                        selectedSkillIdx = idx;
                        assignSkillToSelectedSlot(filteredSkills.get(idx));
                        return true;
                    }
                    if (this.hoveredSkill != null) {
                        assignSkillToSelectedSlot(this.hoveredSkill);
                        return true;
                    }
                }
            } else if (activeTab == TAB_STUDIO) {
                if (studioTabView.isInsidePreview(mx, my)) {
                    draggingPreview = true;
                    autoSpin = false;
                    return true;
                }
                int ch = studioTabView.hitTestChromaBar(mx, my);
                if (ch >= 0) {
                    draggingChromaChannel = ch;
                    updateChromaChannelFromMouse(ch, mx);
                    return true;
                }
                if (studioTabView.handlePillClick(mx, my)) {
                    return true;
                }
            } else if (activeTab == TAB_PROFILES) {
                if (profilesTabView.handleClick(mx, my)) {
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && activeTab == TAB_STUDIO) {
            if (draggingPreview) {
                previewYawDeg = (previewYawDeg + (float) dragX * 1.15f) % 360.0f;
                previewPitchDeg = Mth.clamp(previewPitchDeg + (float) dragY * 0.65f, -32.0f, 28.0f);
                return true;
            }
            if (draggingChromaChannel >= 0) {
                updateChromaChannelFromMouse(draggingChromaChannel, event.x());
                return true;
            }
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            draggingPreview = false;
            if (draggingChromaChannel >= 0) {
                draggingChromaChannel = -1;
                if (chromaDirtyOnRelease) {
                    chromaDirtyOnRelease = false;
                    commitChromaRgb(getCurrentPackedRgb());
                    playUiClick();
                }
                return true;
            }
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (profileNameBox != null && profileNameBox.isFocused()) {
            if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
                commitProfileNameEdit();
                return true;
            }
            if (event.isEscape()) {
                cancelProfileNameEdit();
                return true;
            }
            return super.keyPressed(event);
        }
        if (searchBox == null || !searchBox.isFocused()) {
            if (JCraftClient.ORIGIN_ARSENAL_KEY != null
                    && JCraftClient.ORIGIN_ARSENAL_KEY.getParent().matches(event)) {
                onClose();
                return true;
            }
            int key = event.key();
            if (key == InputConstants.KEY_UP && activeTab == TAB_SKILLS) {
                moveSkillCursor(-1);
                return true;
            }
            if (key == InputConstants.KEY_DOWN && activeTab == TAB_SKILLS) {
                moveSkillCursor(1);
                return true;
            }
            if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) && activeTab == TAB_SKILLS) {
                equipHighlightedSkill();
                return true;
            }
            if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT) {
                MoveClass[] values = MoveClass.values();
                int nextIdx = Math.floorMod(selectedSlot.ordinal() + (key == InputConstants.KEY_RIGHT ? 1 : -1), values.length);
                selectedSlot = values[nextIdx];
                selectedSkillIdx = 0;
                scrollPixels = 0;
                rebuildFiltersAndCatalog();
                playUiClick();
                return true;
            }
            if (key == InputConstants.KEY_PAGEUP) {
                return scrollBy(-SCROLL_STEP * 4);
            }
            if (key == InputConstants.KEY_PAGEDOWN) {
                return scrollBy(SCROLL_STEP * 4);
            }
            if (key == InputConstants.KEY_F) {
                toggleOriginFlight();
                return true;
            }
            if (key == InputConstants.KEY_B) {
                toggleOriginSafeBase();
                return true;
            }
            if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) {
                int idx = key - InputConstants.KEY_1;
                MoveClass[] values = MoveClass.values();
                if (idx < values.length) {
                    selectedSlot = values[idx];
                    selectedSkillIdx = 0;
                    scrollPixels = 0;
                    rebuildFiltersAndCatalog();
                    playUiClick();
                    return true;
                }
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        gui.fill(0, 0, this.width, this.height, 0xAA040208);
        gui.fill(panelLeft, panelTop, panelLeft + panelW, panelTop + panelH, 0xEE0D0A18);
        gui.outline(panelLeft, panelTop, panelW, panelH, 0xFFC084FC);
        gui.fill(panelLeft + 1, panelTop + 17, panelLeft + panelW - 1, panelTop + 18, 0x779333EA);
        gui.fill(leftColX + leftColW + 3, panelTop + 20, leftColX + leftColW + 4, panelTop + panelH - 6, 0x557C3AED);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(gui, mouseX, mouseY, partialTick);

        boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        String titleStr = Component.translatable("jcraft.origin.arsenal.title").getString();
        var hPose = gui.pose();
        hPose.pushMatrix();
        hPose.translate(leftColX, this.panelTop + 5.5f);
        hPose.scale(0.90f, 0.90f);
        gui.text(this.font, OriginArsenalUi.fitText(this.font, titleStr, (int) ((leftColW + 6) / 0.90f)), 0, 0, 0xFFE9D5FF, false);
        hPose.popMatrix();

        boolean sandbox = JServerConfig.ORIGIN_SANDBOX_MODE.getValue();
        String modeShort = freeBinds ? (sandbox ? "Sandbox: ON" : "Free: ON") : "Strict";
        int modeW = Math.round(this.font.width(modeShort) * 0.78f);
        hPose.pushMatrix();
        hPose.translate(panelLeft + panelW - 8 - modeW, panelTop + 6);
        hPose.scale(0.78f, 0.78f);
        gui.text(this.font, modeShort, 0, 0,
                freeBinds ? (sandbox ? 0xFF38BDF8 : 0xFF34D399) : 0xFFFBBF24, false);
        hPose.popMatrix();

        String stepHint = Component.translatable("jcraft.origin.arsenal.hint").getString();
        int hintRegionW = Math.max(40, listW - modeW - 12);
        OriginArsenalUi.drawScaledCenteredText(gui, this.font, stepHint, listX + hintRegionW * 0.5f, panelTop + 6.5f,
                0.70f, hintRegionW, 0xFFC4B5FD);

        renderLeftBindColumn(gui, mouseX, mouseY, freeBinds);
        renderTabSwitcher(gui, mouseX, mouseY);

        switch (activeTab) {
            case TAB_SKILLS -> this.hoveredSkill = skillsTabView.render(
                    gui, this.font, mouseX, mouseY,
                    this.listX, this.listW, this.listY, this.listBottom,
                    ROW_H, ROW_GAP, this.scrollPixels, getMaxScroll(),
                    this.selectedCategory, this.selectedSlot, this.selectedSkillIdx,
                    this.localLoadout, this.filteredSkills);
            case TAB_STUDIO -> {
                ensurePreviewEntity();
                this.rendered3DPreview = studioTabView.render(
                        gui, this.font, mouseX, mouseY, partialTick, this.contentTop,
                        this.previewOrigin, getCurrentSkin(), getOriginSkinLabel(getCurrentSkin()),
                        this.previewYawDeg, this.previewPitchDeg, this.autoSpin,
                        this.previewAnimState, this.previewAnimTicks,
                        this.chromaEnabled, this.chromaR, this.chromaG, this.chromaB, getCurrentPackedRgb());
            }
            case TAB_PROFILES -> profilesTabView.render(
                    gui, this.font, mouseX, mouseY,
                    this.listX, this.listW, this.contentTop, this.contentBottom,
                    this.editingProfileIdx, this.profileDraftNames,
                    this::getOriginSkinLabel, this.cachedSynergies);
            default -> {}
        }

        renderFooter(gui, mouseX, mouseY, freeBinds);
    }

    private void renderLeftBindColumn(GuiGraphicsExtractor gui, int mouseX, int mouseY, boolean freeBinds) {
        gui.text(this.font, Component.translatable("jcraft.origin.arsenal.binds"),
                leftColX, this.panelTop + 20, 0xFFC084FC, false);

        MoveClass[] slots = MoveClass.values();
        for (int i = 0; i < slots.length; i++) {
            MoveClass slot = slots[i];
            int sy = leftRowStartY + i * slotPitch;
            boolean active = (slot == selectedSlot);
            boolean hovered = mouseX >= leftColX && mouseX <= leftColX + leftColW && mouseY >= sy && mouseY <= sy + slotH;

            int bg = active ? 0xEE2B124C : (hovered ? 0xDD1F1236 : 0xBB130C22);
            int border = active ? 0xFFE879F9 : (hovered ? 0xFFA855F7 : 0x556D28D9);
            gui.fill(leftColX, sy, leftColX + leftColW, sy + slotH, bg);
            gui.outline(leftColX, sy, leftColW, slotH, border);

            String equippedId = localLoadout.get(slot);
            OriginSkillCatalog.SkillEntry resolved = OriginSkillCatalog.resolveForSlot(slot, equippedId, freeBinds);
            if (resolved != null) {
                int iconY = sy + Math.max(-2, (slotH - 22) / 2);
                JCraftAbilityHud.renderIcon(gui, leftColX + 1, iconY, resolved.standId(), resolved.getIconName());
            }

            String keyTag = "[" + slotKeyBadge(slot) + "] ";
            String slotTitle = (active ? "▶ " : "") + keyTag + slot.getFriendlyName().getString();
            String moveLabel = resolved != null ? resolved.templateMove().getName().getString() : "-";
            String standShort = resolved != null ? resolved.standType().getData().getInfo().getName().getString() : "";

            int tx = leftColX + 24;
            int maxW = Math.max(28, leftColW - 26);
            int topLineY = sy + (slotH >= 20 ? 2 : 1);
            int subLineY = sy + (slotH >= 20 ? 10 : 9);
            var sPose = gui.pose();
            sPose.pushMatrix();
            sPose.translate(tx, topLineY);
            sPose.scale(0.78f, 0.78f);
            gui.text(this.font, OriginArsenalUi.fitText(this.font, (active ? "§e" : "§d") + slotTitle + " §7• §f" + standShort,
                    (int) (maxW / 0.78f)), 0, 0, 0xFFE9D5FF, false);
            sPose.popMatrix();

            sPose.pushMatrix();
            sPose.translate(tx, subLineY);
            sPose.scale(0.82f, 0.82f);
            gui.text(this.font, OriginArsenalUi.fitText(this.font, moveLabel, (int) (maxW / 0.82f)),
                    0, 0, active ? 0xFFFDE68A : 0xFFC4B5FD, false);
            sPose.popMatrix();
        }
    }

    private void renderTabSwitcher(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        String[] tabKeys = {
                "jcraft.origin.tab.skills",
                "jcraft.origin.tab.studio",
                "jcraft.origin.tab.profiles"
        };
        for (int t = 0; t < Math.min(tabKeys.length, tabPills.size()); t++) {
            PillRect p = tabPills.get(t);
            boolean sel = (t == activeTab);
            boolean hov = p.contains(mouseX, mouseY);
            gui.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(),
                    sel ? 0xEE4C1D95 : (hov ? 0xDD271344 : 0xAA160C28));
            gui.outline(p.x(), p.y(), p.w(), p.h(),
                    sel ? 0xFFF0ABFC : (hov ? 0xFFC084FC : 0x667C3AED));
            String label = Component.translatable(tabKeys[t]).getString();
            if (t == TAB_PROFILES && cachedSynergies.activeCount() > 0) {
                label = label + " (" + cachedSynergies.activeCount() + ")";
            }
            OriginArsenalUi.drawScaledCenteredText(gui, this.font, label, p.x() + p.w() / 2.0f, p.y() + 3.5f,
                    0.74f, p.w() - 6, sel ? 0xFFFDE68A : 0xFFE9D5FF);
        }
    }

    private void renderFooter(GuiGraphicsExtractor gui, int mouseX, int mouseY, boolean freeBinds) {
        int descY = this.panelTop + this.panelH - 31;
        boolean hasToast = statusMessage != null && System.currentTimeMillis() < statusUntilMs;
        OriginPendingLoadoutManager.LockInfo liveLock = getClientLockInfo();
        String pendingLabel = OriginPendingLoadoutManager.getPendingLabel();
        var dPose = gui.pose();
        if (liveLock != null || pendingLabel != null) {
            boolean isQueued = pendingLabel != null;
            String bannerText;
            if (isQueued && OriginPendingLoadoutManager.isAwaitingServerConfirmation() && liveLock == null) {
                bannerText = "⏳ " + Component.translatable("jcraft.origin.arsenal.pending_confirming", pendingLabel).getString();
            } else if (isQueued) {
                String waitLabel = liveLock != null
                        ? liveLock.shortWaitLabel()
                        : Component.translatable("jcraft.origin.arsenal.waiting_combat_short").getString();
                bannerText = "⏳ " + Component.translatable("jcraft.origin.arsenal.pending_status", pendingLabel, waitLabel).getString();
            } else {
                bannerText = "⚠ " + liveLock.detailMessage();
            }
            int toastBg = isQueued ? 0xEE0F2942 : 0xEE3B1D0A;
            int toastBorder = isQueued ? 0xFF38BDF8 : 0xFFFBBF24;
            int toastColor = isQueued ? 0xFFBAE6FD : 0xFFFDE68A;
            gui.fill(listX, descY - 2, listX + listW, descY + 10, toastBg);
            gui.outline(listX, descY - 2, listW, 12, toastBorder);
            dPose.pushMatrix();
            dPose.translate(listX + 4, descY + 0.5f);
            dPose.scale(0.80f, 0.80f);
            gui.text(this.font, OriginArsenalUi.fitText(this.font, bannerText, (int) ((listW - 8) / 0.80f)), 0, 0, toastColor, true);
            dPose.popMatrix();
        } else if (hasToast) {
            boolean isWarn = statusMessage.startsWith("⚠");
            int toastBg = isWarn ? 0xEE3B1D0A : 0xEE102E26;
            int toastBorder = isWarn ? 0xFFFBBF24 : 0xFF34D399;
            int toastColor = isWarn ? 0xFFFDE68A : 0xFFA7F3D0;
            gui.fill(listX, descY - 2, listX + listW, descY + 10, toastBg);
            gui.outline(listX, descY - 2, listW, 12, toastBorder);
            dPose.pushMatrix();
            dPose.translate(listX + 4, descY + 0.5f);
            dPose.scale(0.80f, 0.80f);
            gui.text(this.font, OriginArsenalUi.fitText(this.font, statusMessage, (int) ((listW - 8) / 0.80f)), 0, 0, toastColor, true);
            dPose.popMatrix();
        } else if (activeTab == TAB_SKILLS) {
            String currentEquippedId = localLoadout.get(selectedSlot);
            OriginSkillCatalog.SkillEntry cursorEntry = (!filteredSkills.isEmpty() && selectedSkillIdx >= 0 && selectedSkillIdx < filteredSkills.size())
                    ? filteredSkills.get(selectedSkillIdx)
                    : null;
            OriginSkillCatalog.SkillEntry preview = hoveredSkill != null
                    ? hoveredSkill
                    : (cursorEntry != null ? cursorEntry : OriginSkillCatalog.resolveForSlot(selectedSlot, currentEquippedId, freeBinds));
            if (preview != null) {
                List<FormattedCharSequence> lines = this.font.split(preview.templateMove().getDescription(), Math.max(80, listW - 6));
                if (!lines.isEmpty()) {
                    dPose.pushMatrix();
                    dPose.translate(listX, descY);
                    dPose.scale(0.80f, 0.80f);
                    gui.text(this.font, lines.get(0), 0, 0, 0xFFD8B4FE, false);
                    dPose.popMatrix();
                }
            }
        } else {
            String synLine = Component.translatable("jcraft.origin.synergies.badge", cachedSynergies.activeCount()).getString();
            dPose.pushMatrix();
            dPose.translate(listX, descY);
            dPose.scale(0.80f, 0.80f);
            gui.text(this.font, OriginArsenalUi.fitText(this.font, synLine, (int) (listW / 0.80f)), 0, 0,
                    cachedSynergies.activeCount() > 0 ? 0xFF34D399 : 0xFFA78BFA, false);
            dPose.popMatrix();
        }

        if (flightTogglePill != null && safeBaseTogglePill != null) {
            LocalPlayer lp = Minecraft.getInstance().player;
            CommonStandComponent comp = lp != null ? JComponentPlatformUtils.getStandComponent(lp) : null;
            boolean flightOn = comp != null && comp.isOriginSovereignFlight();
            boolean safeOn = comp != null && comp.isOriginSafeBase();

            boolean fHov = flightTogglePill.contains(mouseX, mouseY);
            gui.fill(flightTogglePill.x(), flightTogglePill.y(),
                    flightTogglePill.x() + flightTogglePill.w(), flightTogglePill.y() + flightTogglePill.h(),
                    fHov ? 0xEE2E1065 : (flightOn ? 0xDD0F2E28 : 0xAA160C28));
            gui.outline(flightTogglePill.x(), flightTogglePill.y(), flightTogglePill.w(), flightTogglePill.h(),
                    fHov ? 0xFFFDE047 : (flightOn ? 0xFF34D399 : 0x667C3AED));
            OriginArsenalUi.drawScaledCenteredText(gui, this.font,
                    Component.translatable(flightOn ? "jcraft.origin.arsenal.flight_on" : "jcraft.origin.arsenal.flight_off").getString(),
                    flightTogglePill.x() + flightTogglePill.w() / 2.0f, flightTogglePill.y() + 4.0f,
                    0.72f, flightTogglePill.w() - 4,
                    fHov ? 0xFFFDE047 : (flightOn ? 0xFFA7F3D0 : 0xFFE9D5FF));

            boolean bHov = safeBaseTogglePill.contains(mouseX, mouseY);
            gui.fill(safeBaseTogglePill.x(), safeBaseTogglePill.y(),
                    safeBaseTogglePill.x() + safeBaseTogglePill.w(), safeBaseTogglePill.y() + safeBaseTogglePill.h(),
                    bHov ? 0xEE2E1065 : (safeOn ? 0xDD0F2438 : 0xAA160C28));
            gui.outline(safeBaseTogglePill.x(), safeBaseTogglePill.y(), safeBaseTogglePill.w(), safeBaseTogglePill.h(),
                    bHov ? 0xFFFDE047 : (safeOn ? 0xFF38BDF8 : 0x667C3AED));
            OriginArsenalUi.drawScaledCenteredText(gui, this.font,
                    Component.translatable(safeOn ? "jcraft.origin.arsenal.safe_base_on" : "jcraft.origin.arsenal.safe_base_off").getString(),
                    safeBaseTogglePill.x() + safeBaseTogglePill.w() / 2.0f, safeBaseTogglePill.y() + 4.0f,
                    0.72f, safeBaseTogglePill.w() - 4,
                    bHov ? 0xFFFDE047 : (safeOn ? 0xFFBAE6FD : 0xFFE9D5FF));
        }

        if (footerSynergyBadge != null) {
            String badgeText = activeTab == TAB_SKILLS
                    ? (filteredSkills.size() + " • ✦" + cachedSynergies.activeCount())
                    : Component.translatable("jcraft.origin.synergies.badge", cachedSynergies.activeCount()).getString();
            boolean hov = footerSynergyBadge.contains(mouseX, mouseY);
            int synCount = cachedSynergies.activeCount();
            gui.fill(footerSynergyBadge.x(), footerSynergyBadge.y(),
                    footerSynergyBadge.x() + footerSynergyBadge.w(), footerSynergyBadge.y() + footerSynergyBadge.h(),
                    synCount > 0 ? (hov ? 0xEE183C32 : 0xBB102A23) : (hov ? 0xDD24133E : 0x99140D24));
            gui.outline(footerSynergyBadge.x(), footerSynergyBadge.y(), footerSynergyBadge.w(), footerSynergyBadge.h(),
                    synCount > 0 ? 0xFF34D399 : 0x667C3AED);
            OriginArsenalUi.drawScaledCenteredText(gui, this.font, badgeText,
                    footerSynergyBadge.x() + footerSynergyBadge.w() / 2.0f,
                    footerSynergyBadge.y() + 4.0f, 0.72f, footerSynergyBadge.w() - 4,
                    synCount > 0 ? 0xFFA7F3D0 : 0xFFC4B5FD);
        }
    }

    public double getLeftSlotCenterX() {
        return leftColX + leftColW * 0.5;
    }

    public double getLeftSlotCenterY(MoveClass slot) {
        return leftRowStartY + slot.ordinal() * slotPitch + slotH * 0.5;
    }

    public double getFirstNonOriginSkillCenterX() {
        return listX + listW * 0.5;
    }

    public double getSkillRowCenterY(int visibleRowIndex) {
        return listY + visibleRowIndex * (ROW_H + ROW_GAP) + ROW_H * 0.5;
    }

    public int findFirstSkillIndexFromStand(String standIdPrefix) {
        for (int i = 0; i < filteredSkills.size(); i++) {
            if (filteredSkills.get(i).id().startsWith(standIdPrefix)) {
                return i;
            }
        }
        return -1;
    }

    public MoveClass getSelectedSlot() {
        return selectedSlot;
    }

    public int getRowPitch() {
        return ROW_H + ROW_GAP;
    }

    public int getScrollPixels() {
        return scrollPixels;
    }

    public boolean hasRendered3DPreview() {
        return rendered3DPreview;
    }

    public void applyChromaForTest(int rgb) {
        applyRgbFields(rgb);
        chromaEnabled = rgb >= 0;
        commitChromaRgb(rgb);
    }

    public void saveProfileForTest(int slotIdx, String name) {
        if (slotIdx >= 0 && slotIdx < OriginProfile.MAX_PROFILES) {
            profileDraftNames[slotIdx] = OriginProfile.sanitizeName(name, OriginProfile.defaultNameForSlot(slotIdx));
            saveProfile(slotIdx);
        }
    }

    public void loadProfileForTest(int slotIdx) {
        loadProfile(slotIdx);
    }

    public double getDownArrowButtonCenterX() {
        return scrollDownBtn != null ? scrollDownBtn.getX() + scrollDownBtn.getWidth() * 0.5 : listX + 29;
    }

    public double getDownArrowButtonCenterY() {
        return scrollDownBtn != null ? scrollDownBtn.getY() + scrollDownBtn.getHeight() * 0.5 : panelTop + panelH - 12;
    }

    public double getEquipButtonCenterX() {
        return equipSelectedBtn != null ? equipSelectedBtn.getX() + equipSelectedBtn.getWidth() * 0.5 : listX + 70;
    }

    public double getEquipButtonCenterY() {
        return equipSelectedBtn != null ? equipSelectedBtn.getY() + equipSelectedBtn.getHeight() * 0.5 : panelTop + panelH - 12;
    }
}
