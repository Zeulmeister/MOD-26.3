package net.arna.jcraft.client.gui.screen.origin;

import net.arna.jcraft.api.attack.enums.MoveClass;
import net.arna.jcraft.api.component.living.CommonCooldownsComponent;
import net.arna.jcraft.api.component.living.CommonStandComponent;
import net.arna.jcraft.api.registry.JSoundRegistry;
import net.arna.jcraft.api.registry.JStandTypeRegistry;
import net.arna.jcraft.common.config.JServerConfig;
import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.arna.jcraft.common.network.c2s.OriginLoadoutPacket;
import net.arna.jcraft.common.network.s2c.OriginLoadoutFeedbackPacket;
import net.arna.jcraft.common.stand.OriginProfile;
import net.arna.jcraft.common.stand.OriginSkillCatalog;
import net.arna.jcraft.common.util.CooldownType;
import net.arna.jcraft.common.util.JUtils;
import net.arna.jcraft.platform.JComponentPlatformUtils;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Tracks detailed Stand/cooldown lock state for the Origin Arsenal and queues loadout/profile swaps
 * when triggered during cooldowns so they apply automatically as soon as Origin unlocks.
 */
@Environment(EnvType.CLIENT)
public final class OriginPendingLoadoutManager {
    public record LockInfo(
            boolean busy,
            boolean combatLocked,
            @Nullable String abilityLabel,
            @Nullable String secondsText,
            int activeCount,
            String detailMessage,
            String shortWaitLabel
    ) {}

    private sealed interface PendingAction permits SyncAllAction, LoadProfileAction, ApplyPresetAction, ResetDefaultAction, ImportBuildAction {
        String label();
        @Nullable Map<MoveClass, String> previewSlots();
    }

    private record SyncAllAction(EnumMap<MoveClass, String> loadout, String label) implements PendingAction {
        @Override
        public Map<MoveClass, String> previewSlots() {
            return loadout;
        }
    }

    private record LoadProfileAction(int slotIdx, String label, Map<MoveClass, String> previewSlots) implements PendingAction {}

    private record ApplyPresetAction(String presetId, String label, Map<MoveClass, String> previewSlots) implements PendingAction {}

    private record ResetDefaultAction(String label, Map<MoveClass, String> previewSlots) implements PendingAction {}

    private record ImportBuildAction(OriginProfile profile, String label) implements PendingAction {
        @Override
        public Map<MoveClass, String> previewSlots() {
            return profile.slots();
        }
    }

    private static final int CLEAR_DELAY_TICKS = 2;
    private static final int SERVER_CONFIRM_TIMEOUT_TICKS = 40;

    private static @Nullable PendingAction pendingAction = null;
    private static int clearDelayRemaining = 0;
    private static boolean serverCombatLocked = false;
    private static int clientRecentHurtTicks = 0;
    private static boolean awaitingServerConfirmation = false;
    private static int awaitingTimeoutTicks = 0;
    private static int confirmedAppliedCount = 0;

    private OriginPendingLoadoutManager() {}

    public static @Nullable LockInfo getDetailedLockStatus(final @Nullable LocalPlayer player) {
        if (player == null || player.isCreative()) {
            return null;
        }
        if (JServerConfig.ORIGIN_SANDBOX_MODE.getValue()) {
            if (JUtils.getStand(player) instanceof OriginEntity origin
                    && (origin.getTETime() > 0 || origin.getAccelTime() > 0)) {
                String busyMsg = Component.translatable("jcraft.origin.arsenal.locked_busy").getString();
                String shortLabel = origin.getState().getNativeClipName();
                return new LockInfo(true, false, shortLabel, null, 1, busyMsg, shortLabel);
            }
            return null;
        }
        if (JUtils.getStand(player) instanceof OriginEntity origin
                && (origin.getMoveStun() > 0 || origin.getTETime() > 0 || origin.getAccelTime() > 0 || origin.getFlightTime() > 0)) {
            String busyMsg = Component.translatable("jcraft.origin.arsenal.locked_busy").getString();
            String shortLabel = origin.getFlightTime() > 0 ? "Flight" : origin.getState().getNativeClipName();
            return new LockInfo(true, false, shortLabel, null, 1, busyMsg, shortLabel);
        }

        final CommonCooldownsComponent cds = JComponentPlatformUtils.getCooldowns(player);
        CooldownType longestType = null;
        int maxTicks = 0;
        int activeCount = 0;
        for (CooldownType ct : CooldownType.values()) {
            if (ct.getCategory() == CooldownType.Category.STAND || ct == CooldownType.UTILITY) {
                int ticks = cds.getCooldown(ct);
                if (ticks > 0) {
                    activeCount++;
                    if (ticks > maxTicks) {
                        maxTicks = ticks;
                        longestType = ct;
                    }
                }
            }
        }
        if (longestType != null) {
            final String abilityLabel = resolveCooldownAbilityName(player, longestType);
            final String secondsText = String.format(Locale.ROOT, "%.1fs", maxTicks / 20.0f);
            final String shortWait = activeCount > 1
                    ? abilityLabel + " (" + secondsText + " +" + (activeCount - 1) + ")"
                    : abilityLabel + " (" + secondsText + ")";
            final String detail = Component.translatable(
                    "jcraft.origin.arsenal.locked_cooldown_detail",
                    abilityLabel,
                    activeCount > 1 ? secondsText + " +" + (activeCount - 1) : secondsText
            ).getString();
            return new LockInfo(false, false, abilityLabel, secondsText, activeCount, detail, shortWait);
        }

        if (isCombatLocked(player)) {
            final String detail = Component.translatable("jcraft.origin.arsenal.locked_combat_detail").getString();
            final String shortWait = Component.translatable("jcraft.origin.arsenal.waiting_combat_short").getString();
            return new LockInfo(false, true, shortWait, null, 1, detail, shortWait);
        }
        return null;
    }

    public static boolean isCombatLocked(final @Nullable LocalPlayer player) {
        return player != null && !player.isCreative()
                && (serverCombatLocked || clientRecentHurtTicks > 0 || player.hurtTime > 0);
    }

    public static boolean isCombatLocked() {
        return serverCombatLocked || clientRecentHurtTicks > 0;
    }

    public static boolean isAwaitingServerConfirmation() {
        return awaitingServerConfirmation && pendingAction != null;
    }

    public static int getConfirmedAppliedCount() {
        return confirmedAppliedCount;
    }

    private static String resolveCooldownAbilityName(final LocalPlayer player, final CooldownType ct) {
        final OriginEntity origin = JUtils.getStand(player) instanceof OriginEntity o ? o : null;
        final CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
        final boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();

        MoveClass matchedSlot = null;
        for (MoveClass slot : MoveClass.values()) {
            if (origin != null) {
                OriginSkillCatalog.SkillEntry eq = origin.getEquippedSkill(slot);
                if (eq != null) {
                    CooldownType resolved = OriginEntity.resolveBoundCooldownType(
                            slot, eq.sourceSlot(), eq.sourceEntry().getCooldownType(), JServerConfig.ORIGIN_SANDBOX_MODE.getValue());
                    if (resolved == ct) {
                        return eq.templateMove().getName().getString();
                    }
                }
            }
            if (slot.getDefaultCooldownType() == ct && matchedSlot == null) {
                matchedSlot = slot;
            }
        }
        if (matchedSlot != null) {
            String rawId = comp.getOriginSlot(matchedSlot);
            OriginSkillCatalog.SkillEntry entry = OriginSkillCatalog.resolveForSlot(matchedSlot, rawId, freeBinds);
            if (entry != null) {
                return entry.templateMove().getName().getString();
            }
            return matchedSlot.getFriendlyName().getString();
        }
        return switch (ct) {
            case STAND_LIGHT -> MoveClass.LIGHT.getFriendlyName().getString();
            case STAND_HEAVY -> MoveClass.HEAVY.getFriendlyName().getString();
            case STAND_BARRAGE -> MoveClass.BARRAGE.getFriendlyName().getString();
            case STAND_SP1 -> MoveClass.SPECIAL1.getFriendlyName().getString();
            case STAND_SP2 -> MoveClass.SPECIAL2.getFriendlyName().getString();
            case STAND_SP3 -> MoveClass.SPECIAL3.getFriendlyName().getString();
            case STAND_ULTIMATE -> MoveClass.ULTIMATE.getFriendlyName().getString();
            case STAND_TOSS -> MoveClass.TOSS.getFriendlyName().getString();
            case UTILITY -> MoveClass.UTILITY.getFriendlyName().getString();
            default -> ct.name();
        };
    }

    public static void queueSyncAll(final Map<MoveClass, String> loadout, final String label) {
        pendingAction = new SyncAllAction(new EnumMap<>(loadout), label);
        clearDelayRemaining = CLEAR_DELAY_TICKS;
        awaitingServerConfirmation = false;
        awaitingTimeoutTicks = 0;
    }

    public static void queueLoadProfile(final int slotIdx, final String name, final Map<MoveClass, String> previewSlots) {
        pendingAction = new LoadProfileAction(slotIdx, name, new EnumMap<>(previewSlots));
        clearDelayRemaining = CLEAR_DELAY_TICKS;
        awaitingServerConfirmation = false;
        awaitingTimeoutTicks = 0;
    }

    public static void queueApplyPreset(final String presetId, final String label, final Map<MoveClass, String> previewSlots) {
        pendingAction = new ApplyPresetAction(presetId, label, new EnumMap<>(previewSlots));
        clearDelayRemaining = CLEAR_DELAY_TICKS;
        awaitingServerConfirmation = false;
        awaitingTimeoutTicks = 0;
    }

    public static void queueResetDefault(final String label) {
        EnumMap<MoveClass, String> defaults = new EnumMap<>(MoveClass.class);
        for (MoveClass slot : MoveClass.values()) {
            defaults.put(slot, OriginSkillCatalog.getDefaultId(slot));
        }
        pendingAction = new ResetDefaultAction(label, defaults);
        clearDelayRemaining = CLEAR_DELAY_TICKS;
        awaitingServerConfirmation = false;
        awaitingTimeoutTicks = 0;
    }

    public static void queueImportBuild(final OriginProfile profile, final String label) {
        pendingAction = new ImportBuildAction(profile, label);
        clearDelayRemaining = CLEAR_DELAY_TICKS;
        awaitingServerConfirmation = false;
        awaitingTimeoutTicks = 0;
    }

    public static void clear() {
        pendingAction = null;
        clearDelayRemaining = 0;
        awaitingServerConfirmation = false;
        awaitingTimeoutTicks = 0;
    }

    public static boolean hasPending() {
        return pendingAction != null;
    }

    public static @Nullable String getPendingLabel() {
        return pendingAction != null ? pendingAction.label() : null;
    }

    public static @Nullable Map<MoveClass, String> getPendingLoadoutPreview() {
        return pendingAction != null ? pendingAction.previewSlots() : null;
    }

    public static void tick(final Minecraft client) {
        final LocalPlayer player = client.player;
        if (player == null) {
            serverCombatLocked = false;
            clientRecentHurtTicks = 0;
            clear();
            return;
        }
        if (player.hurtTime > 0) {
            clientRecentHurtTicks = 10;
        } else if (clientRecentHurtTicks > 0) {
            clientRecentHurtTicks--;
        }

        if (pendingAction == null) {
            awaitingServerConfirmation = false;
            awaitingTimeoutTicks = 0;
            return;
        }
        if (!player.isAlive()) {
            clear();
            return;
        }
        final CommonStandComponent standComp = JComponentPlatformUtils.getStandComponent(player);
        if (standComp.getType() != JStandTypeRegistry.ORIGIN.get()) {
            clear();
            return;
        }
        if (awaitingServerConfirmation) {
            if (awaitingTimeoutTicks > 0) {
                awaitingTimeoutTicks--;
                return;
            }
            // Retry safely if a confirmation packet was lost (e.g. dimension transition).
            awaitingServerConfirmation = false;
            clearDelayRemaining = CLEAR_DELAY_TICKS;
        }
        if (getDetailedLockStatus(player) != null) {
            clearDelayRemaining = CLEAR_DELAY_TICKS;
            return;
        }
        if (clearDelayRemaining > 0) {
            clearDelayRemaining--;
            return;
        }

        sendPendingActionToServer(pendingAction);
        awaitingServerConfirmation = true;
        awaitingTimeoutTicks = SERVER_CONFIRM_TIMEOUT_TICKS;
    }

    public static void handleServerFeedback(final Minecraft client, final int status, final boolean flag) {
        switch (status) {
            case OriginLoadoutFeedbackPacket.STATUS_COMBAT_STATE -> {
                serverCombatLocked = flag;
                if (!flag) {
                    clientRecentHurtTicks = 0;
                }
            }
            case OriginLoadoutFeedbackPacket.STATUS_REJECTED_COMBAT, OriginLoadoutFeedbackPacket.STATUS_REJECTED_OTHER -> {
                awaitingServerConfirmation = false;
                awaitingTimeoutTicks = 0;
                clearDelayRemaining = 4;
                if (flag || status == OriginLoadoutFeedbackPacket.STATUS_REJECTED_COMBAT) {
                    serverCombatLocked = true;
                }
            }
            case OriginLoadoutFeedbackPacket.STATUS_APPLIED -> {
                final PendingAction confirmed = pendingAction;
                if (confirmed == null) {
                    return;
                }
                pendingAction = null;
                clearDelayRemaining = 0;
                awaitingServerConfirmation = false;
                awaitingTimeoutTicks = 0;
                confirmedAppliedCount++;
                final LocalPlayer player = client.player;
                if (player != null) {
                    final CommonStandComponent comp = JComponentPlatformUtils.getStandComponent(player);
                    applyConfirmedClientState(player, comp, confirmed);
                    client.getSoundManager().play(SimpleSoundInstance.forUI(JSoundRegistry.ORIGIN_BIND.get(), 1.0F));
                    player.sendOverlayMessage(Component.translatable("jcraft.origin.arsenal.pending_applied", confirmed.label()));
                }
            }
            default -> {}
        }
    }

    private static void sendPendingActionToServer(final PendingAction action) {
        final boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        final int maxUlts = OriginSkillCatalog.getEffectiveMaxUltimates();
        switch (action) {
            case SyncAllAction syncAll -> OriginLoadoutPacket.sendSyncAll(sanitizeToMap(syncAll.loadout(), freeBinds, maxUlts));
            case LoadProfileAction loadProf -> OriginLoadoutPacket.sendLoadProfile(loadProf.slotIdx());
            case ApplyPresetAction preset -> OriginLoadoutPacket.sendApplyPreset(preset.presetId());
            case ResetDefaultAction ignored -> OriginLoadoutPacket.sendResetDefault();
            case ImportBuildAction imp -> {
                OriginProfile prof = imp.profile();
                EnumMap<MoveClass, String> clean = sanitizeToMap(prof.slots(), freeBinds, maxUlts);
                int skinCount = JStandTypeRegistry.ORIGIN.get().getData().getInfo().getSkinCount();
                int safeSkin = Mth.clamp(prof.skin(), 0, Math.max(0, skinCount - 1));
                OriginLoadoutPacket.sendImportBuild(new OriginProfile(prof.name(), clean, safeSkin, prof.customGlowRgb()));
            }
        }
    }

    private static void applyConfirmedClientState(
            final LocalPlayer player,
            final CommonStandComponent comp,
            final PendingAction action) {
        final boolean freeBinds = JServerConfig.ORIGIN_FREE_BINDS.getValue();
        final int maxUlts = OriginSkillCatalog.getEffectiveMaxUltimates();

        switch (action) {
            case SyncAllAction syncAll -> comp.setOriginLoadout(sanitizeToMap(syncAll.loadout(), freeBinds, maxUlts));
            case LoadProfileAction loadProf -> {
                OriginProfile prof = comp.getOriginProfile(loadProf.slotIdx());
                if (prof != null) {
                    comp.setOriginLoadout(sanitizeToMap(prof.slots(), freeBinds, maxUlts));
                    comp.setOriginGlowRgb(prof.customGlowRgb());
                    int skinCount = JStandTypeRegistry.ORIGIN.get().getData().getInfo().getSkinCount();
                    comp.setSkin(Mth.clamp(prof.skin(), 0, Math.max(0, skinCount - 1)));
                }
            }
            case ApplyPresetAction preset -> comp.setOriginLoadout(sanitizeToMap(preset.previewSlots(), freeBinds, maxUlts));
            case ResetDefaultAction ignored -> comp.clearOriginLoadout();
            case ImportBuildAction imp -> {
                OriginProfile prof = imp.profile();
                EnumMap<MoveClass, String> clean = sanitizeToMap(prof.slots(), freeBinds, maxUlts);
                int skinCount = JStandTypeRegistry.ORIGIN.get().getData().getInfo().getSkinCount();
                int safeSkin = Mth.clamp(prof.skin(), 0, Math.max(0, skinCount - 1));
                comp.setOriginLoadout(clean);
                comp.setOriginGlowRgb(prof.customGlowRgb());
                comp.setSkin(safeSkin);
            }
        }

        if (JUtils.getStand(player) instanceof OriginEntity origin) {
            origin.setSkin(comp.getSkin());
            origin.setCustomGlowRgb(comp.getOriginGlowRgb());
            origin.rebuildLoadoutFromUser(comp);
        }
    }

    private static EnumMap<MoveClass, String> sanitizeToMap(
            final Map<MoveClass, String> rawSlots,
            final boolean freeBinds,
            final int maxUltimates) {
        EnumMap<MoveClass, OriginSkillCatalog.SkillEntry> sanitized =
                OriginSkillCatalog.sanitizeLoadout(rawSlots, freeBinds, maxUltimates);
        EnumMap<MoveClass, String> out = new EnumMap<>(MoveClass.class);
        for (Map.Entry<MoveClass, OriginSkillCatalog.SkillEntry> e : sanitized.entrySet()) {
            out.put(e.getKey(), e.getValue().id());
        }
        return out;
    }
}
