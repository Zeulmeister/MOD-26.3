package net.arna.jcraft.client.net;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.architectury.networking.NetworkManager;
import dev.architectury.networking.transformers.PacketSink;
import lombok.NonNull;
import lombok.experimental.UtilityClass;
import net.arna.jcraft.JCraft;
import net.arna.jcraft.api.registry.JParticleTypeRegistry;
import net.arna.jcraft.api.spec.JSpec;
import net.arna.jcraft.api.splatter.Splatter;
import net.arna.jcraft.api.stand.StandEntity;
import net.arna.jcraft.client.JClientConfig;
import net.arna.jcraft.client.JCraftClient;
import net.arna.jcraft.client.gui.ServerConfigUI;
import net.arna.jcraft.client.gui.hud.EpitaphOverlay;
import net.arna.jcraft.client.renderer.effects.TimeErasePredictionEffectRenderer;
import net.arna.jcraft.client.rendering.DamageIndicatorManager;
import net.arna.jcraft.client.rendering.handler.CrimsonShaderHandler;
import net.arna.jcraft.client.rendering.handler.MandomRewindShaderHandler;
import net.arna.jcraft.client.rendering.handler.ZaWarudoShaderHandler;
import net.arna.jcraft.client.sound.BoundSoundClient;
import net.arna.jcraft.client.util.BlockBreakerClient;
import net.arna.jcraft.client.util.JClientUtils;
import net.arna.jcraft.client.util.JPlayerAnimHelper;
import net.arna.jcraft.common.config.JServerConfig;
import net.arna.jcraft.common.data.AttackerDataLoader;
import net.arna.jcraft.common.network.s2c.ShaderActivationPacket;
import net.arna.jcraft.common.network.s2c.TimeAccelStatePacket;
import net.arna.jcraft.common.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static net.arna.jcraft.api.registry.JPacketRegistry.*;

/**
 * Packets sent to players must be sent with the appropriate method;
 * {@link NetworkManager#sendToPlayer(ServerPlayer, Identifier, FriendlyByteBuf)} vs. {@link NetworkManager#sendToPlayers(Iterable, Identifier, FriendlyByteBuf)}
 * Iterating through a list of players to send the same buffer object will cause out of bounds packet reads on all but the first iterated client.
 * This is due to {@link NetworkManager#collectPackets(PacketSink, NetworkManager.Side, Identifier, FriendlyByteBuf)} consuming the buffer.
 */

@UtilityClass
public class ClientPacketHandler {
    public static void init() {
        register(S2C_SERVER_CHANNEL_FEEDBACK, ClientPacketHandler::handleChannelFeedback);
        register(S2C_PLAYER_ANIMATION, ClientPacketHandler::handleAnimation);
        register(S2C_SHADER_ACTIVATION, ClientPacketHandler::handleShaderActivation);
        register(S2C_SHADER_DEACTIVATION, ClientPacketHandler::handleShaderDeactivation);
        register(S2C_TIME_ACCELERATION_STATE, ClientPacketHandler::handleTimeAccelState);
        register(S2C_EPITAPH_STATE, ClientPacketHandler::handleEpitaphOverlayState);
        register(S2C_TIME_ERASE_PREDICTION_STATE, ClientPacketHandler::handlePredictionState);
        register(S2C_SERVER_CONFIG, ClientPacketHandler::handleServerConfig);
        register(S2C_J_EXPLOSION, ClientPacketHandler::handleJExplosion);
        register(S2C_COMBO_COUNTER, ClientPacketHandler::handleComboCounter);
        register(S2C_TIME_STOP, ClientPacketHandler::handleTimeStop);
        register(S2C_SPLATTER, ClientPacketHandler::handleSplatter);
        register(S2C_STAND_HURT, ClientPacketHandler::handleStandHurt);
        register(S2C_PREDICTION_UPDATE, ClientPacketHandler::handlePrediction);
        register(S2C_MAGNETIC_FIELD_PARTICLE, ClientPacketHandler::handleMagneticFieldParticle);
        register(S2C_ATTACKER_DATA, ClientPacketHandler::handleAttackerData);
        register(S2C_MANDOM_DATA, ClientPacketHandler::handleMandomData);
        register(S2C_IPS_TRIGGERED, ClientPacketHandler::handleIPSTriggered);
        register(S2C_DAMAGE_NUMBER, ClientPacketHandler::handleDamageNumber);
        register(S2C_BLOCK_BREAKAGE, ClientPacketHandler::handleBlockBreakage);
        register(S2C_BOUND_SOUND, ClientPacketHandler::handleBoundSound);
        register(S2C_COLOR_SHIFT, ClientPacketHandler::handleColorShift);
        register(S2C_KINETIC_TS_COUNT, ClientPacketHandler::handleKineticTsCount);
        register(S2C_STAND_PILOT_SYNC, ClientPacketHandler::handleStandPilotSync);
        register(S2C_ORIGIN_LOADOUT_FEEDBACK, ClientPacketHandler::handleOriginLoadoutFeedback);
    }

    private static void handleOriginLoadoutFeedback(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final int status = buf.readVarInt();
        final boolean flag = buf.readBoolean();
        client.execute(() -> net.arna.jcraft.client.gui.screen.origin.OriginPendingLoadoutManager.handleServerFeedback(
                client, status, flag));
    }

    private static void handleStandPilotSync(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final int entityId = buf.readVarInt();
        final double x = buf.readDouble();
        final double y = buf.readDouble();
        final double z = buf.readDouble();
        final boolean syncRot = buf.readBoolean();
        final float yRot = syncRot ? buf.readFloat() : 0.0f;
        final float xRot = syncRot ? buf.readFloat() : 0.0f;
        client.execute(() -> net.arna.jcraft.client.remote.StandRemoteControlHandler.applyServerReconciliation(
                client, entityId, x, y, z, syncRot, yRot, xRot));
    }

    private static void handleColorShift(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final int duration = buf.readInt();
        final float intensity = buf.readFloat();
        client.execute(() -> {
            if (JClientConfig.getInstance().isColorShiftEnabled()) {
                net.arna.jcraft.client.rendering.handler.ColorShiftShaderHandler.INSTANCE.trigger(duration, intensity);
            }
            net.arna.jcraft.client.rendering.JoJoOnomatopoeiaRenderer.triggerBurst(true, duration);
        });
    }

    private static void handleKineticTsCount(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final int count = buf.readVarInt();
        client.execute(() -> net.arna.jcraft.client.gui.hud.JoJoAnimeHudRenderer.setClientSuspendedProjectiles(count));
    }

    private static void handleBoundSound(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        BoundSoundClient.onBoundSoundPacket(client, buf);
    }

    private static void handleBlockBreakage(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        BlockBreakerClient.onBreakagePacket(buf);
    }

    private static void handleDamageNumber(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        int entityId = buf.readInt();
        float damageAmount = buf.readFloat();

        // Execute on client thread
        client.execute(() -> {
            Entity entity = Minecraft.getInstance().level.getEntity(entityId);
            if (entity != null) {
                DamageIndicatorManager.spawnDamageNumber(entity, damageAmount);
            }
        });
    }

    private static void handleIPSTriggered(final @NonNull Minecraft client, FriendlyByteBuf buf) {
        JCraftClient.markIPSTriggered();
    }

    private static void handleAttackerData(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        AttackerDataLoader.readFromBuffer(buf);
    }

    private static final int
            NUM_MAGNETIC_CIRCLES = 16,
            NUM_MAGNETIC_PARTICLES = 32;

    private static void handleMagneticFieldParticle(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final double strength = buf.readDouble();

        final Vec3 pos = new Vec3(
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble()
        );

        client.execute(() -> {
            if (client.level == null) return;

            for (int i = 0; i < NUM_MAGNETIC_CIRCLES; i++) {
                final double phi = i * Math.PI * 2 / NUM_MAGNETIC_CIRCLES;
                Vec3 direction = new Vec3(Math.cos(phi), 0, Math.sin(phi));

                if (strength < 0) // exploding
                    direction = direction.add(JUtils.randUnitVec(client.level.random));

                final Vec3 basePos = pos.add(direction.scale(strength / 2.0));

                for (int j = 0; j < NUM_MAGNETIC_PARTICLES; j++) {
                    final double phi_2 = j * Math.PI * 2 / NUM_MAGNETIC_PARTICLES;
                    final Vec3 horizontalOffset = direction.scale(Math.cos(phi_2));
                    final double verticalOffset = Math.sin(phi_2);

                    client.level.addParticle(
                            ParticleTypes.ENCHANTED_HIT,
                            basePos.x + horizontalOffset.x,
                            basePos.y + horizontalOffset.y + verticalOffset * strength / 2.0,
                            basePos.z + horizontalOffset.z,
                            0.0, 0.0, 0.0
                    );
                }
            }
        });
    }

    private static void handlePrediction(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        if (client.level == null) {
            return;
        }

        final int size = buf.readInt();
        if (size == 0) {
            return;
        }
        for (int i = 0; i < size; i++) {
            final int entID = buf.readInt();
            final Vec3 predictedPos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());

            client.execute(() -> {
                final Entity ent = client.level.getEntity(entID);
                if (ent == null) {
                    return;
                }
                // ent.setPos() is awful in tandem with getTrackedPosition().setPos();
                ent.getPositionCodec().setBase(predictedPos);
            });
        }
    }

    private static void handleTimeStop(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        if (client.level == null) {
            return;
        }

        final boolean isStart = buf.readBoolean();
        final int entID = buf.readInt();

        if (isStart) {
            final Vec3 position = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            final ResourceKey<Level> registryKey = buf.readResourceKey(Registries.DIMENSION);
            int time = buf.readInt();

            client.execute(() -> {
                if (client.level == null) {
                    return;
                }
                final Entity ent = client.level.getEntity(entID);
                if (!(ent instanceof LivingEntity livingEntity)) {
                    return;
                }
                JClientUtils.activeTimestops.removeIf(d -> d == null || d.getUser() == null || d.getUser().getId() == entID);
                JClientUtils.activeTimestops.add(new DimensionData(livingEntity, position, registryKey, time));
                if (client.player != null && client.player.getId() == entID) {
                    net.arna.jcraft.api.misc.ConditionalFlightHandler.engageFlightIfAllowed(client.player);
                }
                net.arna.jcraft.client.rendering.JoJoOnomatopoeiaRenderer.triggerBurst(true, 35);
            });
        } else {
            client.execute(() -> {
                JClientUtils.removeTimestop(entID);
                if (client.player != null && client.player.getId() == entID) {
                    net.arna.jcraft.client.gui.hud.JoJoAnimeHudRenderer.setClientSuspendedProjectiles(0);
                    net.arna.jcraft.api.misc.ConditionalFlightHandler.revokeStaleFlightIfNotAllowed(client.player);
                }
            });
        }
    }

    private static void register(final Identifier id, final Consumer<FriendlyByteBuf> handler) {
        net.arna.jcraft.common.network.JNetwork.registerReceiver(NetworkManager.Side.C2S, id, (buf, context) -> {
            handler.accept(buf);
        });
    }

    private static void register(final Identifier id, final BiConsumer<Minecraft, FriendlyByteBuf> handler) {
        net.arna.jcraft.common.network.JNetwork.registerReceiver(NetworkManager.Side.S2C, id, (buf, context) -> {
            handler.accept(Minecraft.getInstance(), buf);
        });
    }

    public static void handleAnimation(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        if (client.level == null) {
            return;
        }

        final int entID = buf.readInt();
        final String animID = buf.readUtf(); // I know exactly how unoptimized this is, but I fail to care
        final boolean isSpec = buf.readBoolean();

        //JCraft.LOGGER.info("JCRAFT CLIENT:\nRecieving animation packet of animID: " + animID + " for entity ID: " + entID);

        final int moveStun;
        final float animationSpeed;

        if (isSpec) {
            moveStun = buf.readInt();
            animationSpeed = buf.readFloat();
            //JCraft.LOGGER.info("Animation packet is for specs, and has attached moveStun: " + moveStun + " and attackID: " + attackID);
        } else {
            moveStun = 0;
            animationSpeed = 0f;
        }

        client.execute(() -> {
            final Entity ent = client.level.getEntity(entID);
            if (ent instanceof final Player player) {
                if (isSpec) {
                    final JSpec<?, ?> spec = JUtils.getSpec(player);
                    if (spec != null) {
                        spec.moveStun = moveStun;
                    }
                }
                JPlayerAnimHelper.play(player, animID, isSpec ? animationSpeed : 1.0f);
            }
        });
    }

    public static void handleChannelFeedback(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        if (client.level == null || client.player == null) {
            return;
        }

        final short control = buf.readShort();
        switch (control) {
            // Attack hit boxes (disabled â€” drain packet bytes without rendering outlines)
            case (1) -> {
                final int count = buf.readVarInt();
                for (int i = 0; i < count; i++) {
                    buf.readDouble();
                    buf.readDouble();
                    buf.readDouble();
                    buf.readDouble();
                    buf.readDouble();
                    buf.readDouble();
                }
            }

            // Time erase trackers
            case (2) -> {
                double posX = buf.readDouble();
                double posY = buf.readDouble();
                double posZ = buf.readDouble();
                double sizeX = Mth.clamp(buf.readDouble(), 0.1, 100);
                double sizeY = Mth.clamp(buf.readDouble(), 0.1, 100);
                double sizeZ = Mth.clamp(buf.readDouble(), 0.1, 100);

                client.execute(() -> {
                    final Random random = new Random();

                    for (int h = 0; h < 8; ++h) {
                        client.level.addParticle(
                                JParticleTypeRegistry.KCPARTICLE.get(),
                                posX + random.nextDouble(sizeX) - sizeX / 2,
                                posY + random.nextDouble(sizeY),
                                posZ + random.nextDouble(sizeZ) - sizeZ / 2,
                                0.0, 0.0, 0.0
                        );
                    }
                });
            }

            // Generic single particle
            case (3) -> {
                final double x = buf.readDouble();
                final double y = buf.readDouble();
                final double z = buf.readDouble();
                final JParticleType particleType = net.arna.jcraft.api.misc.JByteBufUtils.readEnum(buf, JParticleType.class);

                client.execute(() -> client.level.addParticle(particleType.getParticleType(), false, true, x, y, z, 0, 0, 0));
            }

            // Complex hit spark
            case (5) -> {
                final double x = buf.readDouble();
                final double y = buf.readDouble();
                final double z = buf.readDouble();
                final JParticleType particleType = net.arna.jcraft.api.misc.JByteBufUtils.readEnum(buf, JParticleType.class);
                final int sparkCount = buf.readInt();
                final double speed = buf.readDouble();

                client.execute(() -> {
                    final Random random = new Random();
                    final net.minecraft.core.particles.ParticleOptions type = particleType.getParticleType();
                    for (int i = 0; i < sparkCount; i++) {
                        final Vec3 vel = JUtils.randUnitVec(random);
                        client.level.addParticle(type, false, false, x + random.nextGaussian() * 0.33, y + random.nextGaussian() * 0.33, z + random.nextGaussian() * 0.33, vel.x * speed, vel.y * speed, vel.z * speed);
                    }
                });
            }

            // Return to Zero trackers
            case (7) -> {
                final int entID = buf.readInt();
                final Vec3 originalPos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());

                client.execute(() -> {
                    final Entity ent = client.level.getEntity(entID);
                    if (ent == null) {
                        return;
                    }
                    final Vec3 currentPos = ent.getEyePosition();
                    final Vec3 originalToCurrent = currentPos.subtract(originalPos).normalize();
                    for (double h = 0; h < currentPos.distanceTo(originalPos); ++h) {
                        client.level.addParticle(
                                ParticleTypes.ELECTRIC_SPARK,
                                originalPos.x + originalToCurrent.x * h, originalPos.y + originalToCurrent.y * h, originalPos.z + originalToCurrent.z * h,
                                -originalToCurrent.x, -originalToCurrent.y, -originalToCurrent.z
                        );
                    }
                });
            }

            // Bites the Dust tracker
            case (9) -> {
                final double v1x = buf.readDouble();
                final double v1y = buf.readDouble();
                final double v1z = buf.readDouble();

                final double v2x = buf.readDouble();
                final double v2y = buf.readDouble();
                final double v2z = buf.readDouble();

                final double oX = buf.readDouble();
                final double oY = buf.readDouble();
                final double oZ = buf.readDouble();

                final boolean inRange = buf.readBoolean();

                client.execute(() -> {
                    final Random random = new Random();

                    for (int h = 0; h < 16; ++h) {
                        final double x = v1x + random.nextDouble(v2x) - v2x / 2;
                        final double y = v1y + random.nextDouble(v2y) - v2y / 2;
                        final double z = v1z + random.nextDouble(v2z) - v2z / 2;

                        client.level.addParticle(
                                inRange ? ParticleTypes.WAX_OFF : ParticleTypes.GLOW,
                                x, y, z, 0, 0, 0);
                    }

                    for (int h = 0; h < 8; ++h) {
                        final double x = oX + random.nextDouble(v2x) - v2x / 2;
                        final double y = oY + random.nextDouble(v2y) - v2y / 2;
                        final double z = oZ + random.nextDouble(v2z) - v2z / 2;

                        client.level.addParticle(
                                ParticleTypes.GLOW,
                                x, y, z, 0, 0, 0);
                    }
                });
            }

            // Crossfire hurricane
            case (10) -> {
                final Random random = new Random();
                final double x = buf.readDouble();
                final double y = buf.readDouble();
                final double z = buf.readDouble();

                client.execute(() -> {
                    for (int h = 0; h < 360; ++h) {
                        client.level.addParticle(
                                random.nextInt(0, 5) > 3 ? ParticleTypes.LAVA : ParticleTypes.FLAME,
                                x + Math.sin(h) * 4 + random.nextGaussian() * 2, y + random.nextGaussian() * 1.5, z + Math.cos(h) * 4 + random.nextGaussian() * 2,
                                Math.sin(h + 1.57) / 4, 0, Math.cos(h + 1.57) / 4);
                    }
                });
            }

            // Fool Dust Cloud
            case (11) -> {
                final double x = buf.readDouble();
                final double y = buf.readDouble();
                final double z = buf.readDouble();
                final double size = buf.readDouble();

                client.execute(() -> {
                    final Random random = new Random();
                    for (int h = 0; h < size * 128; ++h) {
                        client.level.addParticle(
                                new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                                x + random.nextGaussian() * size,
                                y + random.nextGaussian() * size,
                                z + random.nextGaussian() * size,
                                0, 0, 0);
                    }
                });
            }

            // Reset Player Animation
            case (13) -> {
                final int entID = buf.readInt();

                client.execute(() -> {
                    Entity ent = client.level.getEntity(entID);
                    if (ent instanceof Player player) {
                        JPlayerAnimHelper.stop(player);
                    }
                });
            }

            // hitscan trace particle
            case (14) -> {
                final double x = buf.readDouble();
                final double y = buf.readDouble();
                final double z = buf.readDouble();
                final double velX = buf.readDouble();
                final double velY = buf.readDouble();
                final double velZ = buf.readDouble();
                final JParticleType particleType = net.arna.jcraft.api.misc.JByteBufUtils.readEnum(buf, JParticleType.class);

                client.execute(() -> client.level.addParticle(particleType.getParticleType(), false, true, x, y, z, velX, velY, velZ));
            }

            // Aura-colored afterimage trail (mode 0) or Time Skip warp echo (mode 1)
            case (JVisualFeedback.CONTROL_AURA_AFTERIMAGE) -> {
                final byte mode = buf.readByte();
                final int entityId = buf.readInt();
                final int rgb = buf.readInt();
                if (mode == 0) {
                    final int duration = buf.readInt();
                    client.execute(() -> net.arna.jcraft.client.rendering.AuraAfterimageManager.triggerTrail(entityId, rgb, duration));
                } else {
                    final Vec3 fromPos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                    final Vec3 toPos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                    client.execute(() -> net.arna.jcraft.client.rendering.AuraAfterimageManager.triggerWarp(entityId, rgb, fromPos, toPos));
                }
            }

            // Heavy & Ultimate impact frame + micro camera shake
            case (JVisualFeedback.CONTROL_IMPACT_EFFECT) -> {
                final Vec3 impactPos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                final float intensity = buf.readFloat();
                final int rgb = buf.readInt();
                final boolean isUltimate = buf.readBoolean();
                client.execute(() -> net.arna.jcraft.client.rendering.CombatImpactEffects.trigger(impactPos, intensity, rgb, isUltimate));
            }
        }
    }

    public static void handleMandomData(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final int entID = buf.readInt();
        final Vec3 originalPos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        final float r = buf.readFloat();
        final float g = buf.readFloat();
        final float b = buf.readFloat();

        client.execute(() -> {
            final Entity ent = client.level.getEntity(entID);
            if (ent == null || ent.isInvisible() || JClientUtils.shouldNotRender(ent) || ent instanceof StandEntity<?,?>) {
                return;
            }
            final Vec3 currentPos = ent.position();
            final Vec3 originalToCurrent = currentPos.subtract(originalPos).normalize();
            for (double h = 0; h < currentPos.distanceTo(originalPos); ++h) {
                client.level.addParticle(
                        new DustParticleOptions(net.minecraft.util.ARGB.colorFromFloat(1.0f, r, g, b), 1.0f),
                        originalPos.x + originalToCurrent.x * h,
                        originalPos.y + originalToCurrent.y * h,
                        originalPos.z + originalToCurrent.z * h,
                        -originalToCurrent.x, -originalToCurrent.y, -originalToCurrent.z
                );
            }
        });
    }

    public static void handleShaderActivation(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final int delay = buf.readInt();
        final int duration = buf.readInt();
        final ShaderActivationPacket.Type type = ShaderActivationPacket.Type.byName(buf.readUtf());
        final Level world = client.level;
        if (world == null) {
            return;
        }

        switch (type) {
            case NONE -> {
            }
            case ZA_WARUDO -> {
                final int id = buf.readInt();
                client.execute(() -> {
                    if (client.level == null) {
                        return;
                    }
                    final Entity sourceShader = client.level.getEntity(id);
                    if (sourceShader instanceof final LivingEntity livingEntity) {
                        ZaWarudoShaderHandler zaWarudoShaderHandler = ZaWarudoShaderHandler.INSTANCE;
                        zaWarudoShaderHandler.shaderSourceEntity = livingEntity;
                        zaWarudoShaderHandler.effectLength = duration;
                        zaWarudoShaderHandler.ticks = 0;
                        zaWarudoShaderHandler.radius = 0f;
                        zaWarudoShaderHandler.prevRadius = 0f;
                        zaWarudoShaderHandler.shouldRender = true;
                    }
                });
            }
            case CRIMSON -> client.execute(() -> {
                if (!JClientConfig.getInstance().isTimeEraseShader()) {
                    return;
                }

                final CrimsonShaderHandler crimsonShaderHandler = CrimsonShaderHandler.INSTANCE;
                crimsonShaderHandler.effectLength = duration;
                crimsonShaderHandler.shouldRender = true;


            });
            case MANDOM_REWIND -> {
                final float r = buf.readFloat();
                final float g = buf.readFloat();
                final float b = buf.readFloat();
                client.execute(() -> {
                    MandomRewindShaderHandler mandomHandler = MandomRewindShaderHandler.INSTANCE;
                    mandomHandler.duration = duration;
                    // shaderColor handled by 26.3 post_effect uniform
                    mandomHandler.shouldRender = true;
                });
            }
        }
    }

    public static void handleShaderDeactivation(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final ShaderActivationPacket.Type type = ShaderActivationPacket.Type.byName(buf.readUtf());
        switch (type) {
            case NONE -> {
            }
            case ZA_WARUDO -> client.execute(() -> ZaWarudoShaderHandler.INSTANCE.reset());
            case CRIMSON -> client.execute(() -> {
                CrimsonShaderHandler crimsonShaderHandler = CrimsonShaderHandler.INSTANCE;
                crimsonShaderHandler.shouldRender = false;
                crimsonShaderHandler.renderingEffect = false;
            });
            case MANDOM_REWIND -> client.execute(() -> {
                MandomRewindShaderHandler mandomHandler = MandomRewindShaderHandler.INSTANCE;
                mandomHandler.shouldRender = false;
                mandomHandler.renderingEffect = false;
            });
        }
    }

    public static void handleTimeAccelState(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final TimeAccelStatePacket.State state = net.arna.jcraft.api.misc.JByteBufUtils.readEnum(buf, TimeAccelStatePacket.State.class);
        final int entityId = buf.readVarInt();

        switch (state) {
            case START -> {
                final int duration = buf.readVarInt();
                final long startTime = buf.readLong();
                client.execute(() -> TimeAccelStatePacket.addAcceleration(entityId, (int) (duration - (System.currentTimeMillis() - startTime) / 50), startTime));
            }
            case STOP -> {
                final long serverDayTime = buf.readableBytes() >= 8 ? buf.readLong() : -1L;
                client.execute(() -> TimeAccelStatePacket.finishAccelerationWithSmoothSync(entityId, client.level, serverDayTime));
            }
        }
    }

    public static void handleEpitaphOverlayState(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final boolean start = buf.readBoolean();
        client.execute(() -> {
            if (start) {
                EpitaphOverlay.start();
            } else {
                EpitaphOverlay.stop();
            }
        });
    }

    public static void handlePredictionState(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final boolean start = buf.readBoolean();
        final int length = start ? buf.readVarInt() : 0;

        client.execute(() -> {
            if (start) {
                TimeErasePredictionEffectRenderer.startEffect(length);
            } else {
                TimeErasePredictionEffectRenderer.stopEffect();
            }
        });
    }

    public static void handleServerConfig(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final boolean editable = buf.readBoolean();
        final boolean show = buf.readBoolean();
        final byte[] remaining = new byte[buf.readableBytes()];
        buf.readBytes(remaining);

        client.execute(() -> {
            JServerConfig.readOptions(new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(remaining)));
            if (show) {
                ServerConfigUI.show(editable);
            }
        });
    }

    private static void handleJExplosion(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final double ex = buf.readDouble(), ey = buf.readDouble(), ez = buf.readDouble();
        final float power = buf.readFloat();
        final boolean hasKb = buf.readBoolean();
        final double kbx = hasKb ? buf.readDouble() : 0, kby = hasKb ? buf.readDouble() : 0, kbz = hasKb ? buf.readDouble() : 0;
        final JExplosionModifier modifier = JExplosionModifier.read(buf);
        client.execute(() -> {
            if (client.level != null) {
                var particle = modifier.getParticle() != null
                        ? modifier.getParticle()
                        : net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER;
                Vec3 vel = modifier.getParticleVelocity() != null
                        ? modifier.getParticleVelocity()
                        : new Vec3(1.0, 0.0, 0.0);
                client.level.addParticle(particle, ex, ey, ez, vel.x, vel.y, vel.z);

                if (modifier.getSound() != null) {
                    var soundCategory = modifier.getSoundCategory() != null
                            ? modifier.getSoundCategory()
                            : net.minecraft.sounds.SoundSource.BLOCKS;
                    float volume = modifier.getVolumeGetter() != null
                            ? modifier.getVolumeGetter().apply(client.level.random)
                            : 4.0f;
                    float pitch = modifier.getPitchGetter() != null
                            ? modifier.getPitchGetter().apply(client.level.random)
                            : (1.0f + (client.level.random.nextFloat() - client.level.random.nextFloat()) * 0.2f) * 0.7f;
                    client.level.playLocalSound(ex, ey, ez, modifier.getSound(), soundCategory, volume, pitch, false);
                }
            }
            if (hasKb && client.player != null) {
                client.player.setDeltaMovement(client.player.getDeltaMovement().add(kbx, kby, kbz));
            }
        });
    }

    private static void handleComboCounter(final @NonNull Minecraft client, final FriendlyByteBuf buf) {
        final int counter = buf.readInt();
        final float scaling = buf.readFloat();

        client.execute(() -> {
            JCraftClient.comboCounter = counter;
            if (JCraftClient.comboCounter == 1) {
                JCraftClient.markComboStarted();
            }

            JCraftClient.damageScaling = scaling;
            JCraftClient.framesSinceCounted = 0;
        });
    }

    private static void handleSplatter(final Minecraft client, final FriendlyByteBuf buf) {
        final byte[] data = new byte[buf.readableBytes()];
        buf.readBytes(data);

        client.execute(() -> {
            final ClientLevel world = client.level;
            if (world == null) {
                return;
            }

            JUtils.getSplatterManager(world)
                    .readSplatter(new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(data)));
        });
    }

    private static void handleStandHurt(final Minecraft client, final FriendlyByteBuf buf) {
        final int entityId = buf.readVarInt();
        client.execute(() -> {
            if (client.level == null) {
                return;
            }

            final Entity entity = client.level.getEntity(entityId);
            if (!(entity instanceof final LivingEntity living)) {
                return;
            }

            // LivingEntity#handleStatus(byte) case 2, but without the sound
            //living.limbDistance = 1.5f; TODO check this
            living.invulnerableTime = 20;
            living.hurtTime = living.hurtDuration = 10;
            //living.knockbackVelocity = 0f;
        });
    }

}
