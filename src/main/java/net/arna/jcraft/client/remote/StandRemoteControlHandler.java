package net.arna.jcraft.client.remote;

import net.arna.jcraft.api.stand.StandEntity;
import net.arna.jcraft.client.JCraftClient;
import net.arna.jcraft.common.network.c2s.RemoteControlTogglePacket;
import net.arna.jcraft.common.network.c2s.StandRotationPacket;
import net.arna.jcraft.common.util.JUtils;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Full Pilot Mode client handler (O key): switches camera to StandEntity, syncs 3D movement/rotation,
 * and alerts the player if their vulnerable physical body takes damage.
 */
@Environment(EnvType.CLIENT)
public final class StandRemoteControlHandler {
    private static StandEntity<?, ?> controlledStand = null;
    @Nullable
    private static CameraType previousCameraType = null;
    private static int bodyDangerTicks = 0;
    private static int dangerSoundCooldownTicks = 0;
    private static int dangerAlertSoundCount = 0;
    @Nullable
    private static SoundInstance lastDangerSoundInstance = null;
    private static float lastPlayerHealth = 20.0F;

    private StandRemoteControlHandler() {}

    public static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null) {
            resetCamera(client);
            return;
        }

        if (client.gui.screen() == null && JCraftClient.PILOT_MODE_KEY != null && JCraftClient.PILOT_MODE_KEY.isPressedThisTick()) {
            RemoteControlTogglePacket.send();
        }

        StandEntity<?, ?> stand = JUtils.getStand(player);
        boolean shouldControl = stand != null && stand.isAlive() && stand.isRemoteAndControllable();

        if (shouldControl) {
            if (client.getCameraEntity() != stand) {
                if (controlledStand == null && previousCameraType == null) {
                    previousCameraType = client.options.getCameraType();
                    if (previousCameraType.isFirstPerson()) {
                        client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    }
                }
                stand.yRotO = stand.getYRot();
                stand.xRotO = stand.getXRot();
                stand.yHeadRot = stand.getYRot();
                stand.yHeadRotO = stand.getYRot();
                stand.yBodyRot = stand.getYRot();
                stand.yBodyRotO = stand.getYRot();
                client.setCameraEntity(stand);
                controlledStand = stand;
                lastPlayerHealth = player.getHealth();
                bodyDangerTicks = 0;
            }

            if (controlledStand != null && controlledStand.isAlive()) {
                // Feed local WASD + Jump + Sneak inputs directly to client stand for responsive 3D flight
                int f = (client.options.keyUp.isDown() ? 1 : 0) - (client.options.keyDown.isDown() ? 1 : 0);
                int s = (client.options.keyLeft.isDown() ? 1 : 0) - (client.options.keyRight.isDown() ? 1 : 0);
                boolean jump = client.options.keyJump.isDown();
                boolean sneak = client.options.keyShift.isDown();
                controlledStand.updateRemoteInputs(f, s, jump, sneak);

                controlledStand.yHeadRotO = controlledStand.yHeadRot;
                controlledStand.yBodyRotO = controlledStand.yBodyRot;
                controlledStand.yHeadRot = controlledStand.getYRot();
                controlledStand.yBodyRot = controlledStand.getYRot();

                StandRotationPacket.send(
                        controlledStand.getX(),
                        controlledStand.getY(),
                        controlledStand.getZ(),
                        controlledStand.getYRot(),
                        controlledStand.getXRot()
                );
            }

            if (player.hurtTime > 0 || player.getHealth() < lastPlayerHealth) {
                if (dangerSoundCooldownTicks <= 0) {
                    SoundInstance bell = createCameraLocalAlertSound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.0F, 0.6F);
                    SoundInstance shield = createCameraLocalAlertSound(SoundEvents.SHIELD_BLOCK.value(), 0.9F, 0.8F);
                    client.getSoundManager().play(bell);
                    client.getSoundManager().play(shield);
                    lastDangerSoundInstance = bell;
                    dangerAlertSoundCount++;
                    dangerSoundCooldownTicks = 20;
                }
                bodyDangerTicks = 80;
            }

            lastPlayerHealth = player.getHealth();
            if (bodyDangerTicks > 0) {
                bodyDangerTicks--;
            }
            if (dangerSoundCooldownTicks > 0) {
                dangerSoundCooldownTicks--;
            }
        } else {
            if (controlledStand != null || (client.getCameraEntity() != null && client.getCameraEntity() != player)) {
                resetCamera(client);
            }
            bodyDangerTicks = 0;
            dangerSoundCooldownTicks = 0;
            lastPlayerHealth = player.getHealth();
        }
    }

    public static void applyServerReconciliation(Minecraft client, int entityId, double x, double y, double z,
                                                 boolean syncRot, float yRot, float xRot) {
        if (client.level == null || client.player == null) {
            return;
        }
        Entity entity = client.level.getEntity(entityId);
        if (!(entity instanceof StandEntity<?, ?> stand)
                || stand.getUser() != client.player
                || !stand.isRemoteAndControllable()) {
            return;
        }
        stand.setPos(x, y, z);
        stand.xo = x;
        stand.yo = y;
        stand.zo = z;
        stand.remoteSpeed = Vec3.ZERO;
        stand.setDeltaMovement(Vec3.ZERO);
        if (syncRot) {
            stand.setYRot(yRot);
            stand.setXRot(xRot);
            stand.yRotO = yRot;
            stand.xRotO = xRot;
            stand.yHeadRot = yRot;
            stand.yHeadRotO = yRot;
            stand.yBodyRot = yRot;
            stand.yBodyRotO = yRot;
        }
    }

    public static void resetCamera(Minecraft client) {
        if (previousCameraType != null) {
            if (client.options != null) {
                client.options.setCameraType(previousCameraType);
            }
            previousCameraType = null;
        }
        if (client.player != null) {
            client.player.resetFallDistance();
            if (client.getCameraEntity() != client.player) {
                client.setCameraEntity(client.player);
            }
        }
        controlledStand = null;
        bodyDangerTicks = 0;
        dangerSoundCooldownTicks = 0;
    }

    private static SoundInstance createCameraLocalAlertSound(SoundEvent sound, float volume, float pitch) {
        return new SimpleSoundInstance(
                sound.location(),
                SoundSource.PLAYERS,
                volume,
                pitch,
                SoundInstance.createUnseededRandom(),
                false,
                0,
                SoundInstance.Attenuation.NONE,
                0.0,
                0.0,
                0.0,
                true
        );
    }

    public static boolean isControlling(Minecraft client) {
        return controlledStand != null
                && client.getCameraEntity() == controlledStand
                && controlledStand.isAlive()
                && controlledStand.isRemoteAndControllable();
    }

    @Nullable
    public static StandEntity<?, ?> getControlledStand() {
        return controlledStand;
    }

    public static int getBodyDangerTicks() {
        return bodyDangerTicks;
    }

    public static int getDangerAlertSoundCount() {
        return dangerAlertSoundCount;
    }

    public static boolean isLastDangerSoundNonAttenuated() {
        return lastDangerSoundInstance != null
                && lastDangerSoundInstance.getAttenuation() == SoundInstance.Attenuation.NONE
                && lastDangerSoundInstance.isRelative();
    }

    public static boolean isLastDangerSoundActive(Minecraft client) {
        return lastDangerSoundInstance != null && client.getSoundManager().isActive(lastDangerSoundInstance);
    }
}
