package net.arna.jcraft.common.network.c2s;

import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.arna.jcraft.api.registry.JPacketRegistry;
import net.arna.jcraft.api.stand.StandEntity;
import net.arna.jcraft.common.network.JNetwork;
import net.arna.jcraft.common.util.JUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

public final class StandRotationPacket {
    public static final double MAX_STEP_PER_PACKET = 2.5;

    private StandRotationPacket() {}

    public static boolean isValidTransform(double x, double y, double z, float yRot, float xRot) {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Float.isFinite(yRot) && Float.isFinite(xRot);
    }

    public static Vec3 clampStep(Vec3 currentPos, Vec3 targetPos, double maxStep) {
        Vec3 delta = targetPos.subtract(currentPos);
        double lenSqr = delta.lengthSqr();
        if (lenSqr > maxStep * maxStep) {
            return delta.normalize().scale(maxStep);
        }
        return delta;
    }

    public static FriendlyByteBuf write(double x, double y, double z, float yRot, float xRot) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(yRot);
        buf.writeFloat(xRot);
        return buf;
    }

    public static void send(double x, double y, double z, float yRot, float xRot) {
        JNetwork.sendToServer(JPacketRegistry.C2S_STAND_ROTATION, write(x, y, z, yRot, xRot));
    }

    public static void handle(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        if (buf.readableBytes() < 32) {
            return;
        }
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        float yRot = buf.readFloat();
        float xRot = buf.readFloat();
        if (!isValidTransform(x, y, z, yRot, xRot)) {
            return;
        }
        final float safeYRot = Mth.wrapDegrees(yRot);
        final float safeXRot = Mth.clamp(xRot, -90.0f, 90.0f);

        context.queue(() -> {
            if (!(context.getPlayer() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
                return;
            }
            StandEntity<?, ?> stand = JUtils.getStand(player);
            if (stand != null && stand.isAlive() && stand.isRemoteAndControllable()) {
                double maxRange = stand.getMaxRemoteRange();
                Vec3 targetPos = new Vec3(x, y, z);
                Vec3 userPos = player.position();
                if (userPos.distanceToSqr(targetPos) > maxRange * maxRange) {
                    Vec3 diff = targetPos.subtract(userPos);
                    Vec3 dir = diff.lengthSqr() > 1.0E-6 ? diff.normalize() : Vec3.ZERO;
                    targetPos = userPos.add(dir.scale(maxRange));
                }

                ServerLevel level = player.level();
                if (!level.isLoaded(BlockPos.containing(targetPos))) {
                    return;
                }

                if (stand.getPilotTeleportGraceTicks() > 0) {
                    if (stand.position().distanceToSqr(targetPos) > MAX_STEP_PER_PACKET * MAX_STEP_PER_PACKET) {
                        stand.setYRot(safeYRot);
                        stand.setXRot(safeXRot);
                        stand.setYHeadRot(safeYRot);
                        stand.yBodyRot = safeYRot;
                        stand.xRotO = safeXRot;
                        stand.yRotO = safeYRot;

                        player.setYRot(safeYRot);
                        player.setXRot(safeXRot);
                        player.setYHeadRot(safeYRot);
                        player.yBodyRot = safeYRot;
                        player.xRotO = safeXRot;
                        player.yRotO = safeYRot;

                        stand.sendPilotSync(false);
                        return;
                    }
                    stand.setPilotTeleportGraceTicks(0);
                }

                Vec3 prevPos = stand.position();
                boolean wasClear = level.noCollision(stand, stand.getBoundingBox().deflate(1.0E-3));
                Vec3 step = clampStep(prevPos, targetPos, MAX_STEP_PER_PACKET);

                stand.lastClientRemoteSyncTick = stand.tickCount;
                stand.noPhysics = false;
                stand.setDeltaMovement(Vec3.ZERO);
                stand.move(MoverType.SELF, step);
                stand.setDeltaMovement(Vec3.ZERO);

                boolean rolledBack = false;
                if (wasClear && !level.noCollision(stand, stand.getBoundingBox().deflate(1.0E-3))) {
                    stand.setPos(prevPos.x, prevPos.y, prevPos.z);
                    rolledBack = true;
                }

                if (userPos.distanceToSqr(stand.position()) > maxRange * maxRange) {
                    Vec3 diff = stand.position().subtract(userPos);
                    Vec3 dir = diff.lengthSqr() > 1.0E-6 ? diff.normalize() : Vec3.ZERO;
                    Vec3 clamped = userPos.add(dir.scale(maxRange));
                    if (level.noCollision(stand, stand.getDimensions(stand.getPose()).makeBoundingBox(clamped.x, clamped.y, clamped.z).deflate(1.0E-3))) {
                        stand.setPos(clamped.x, clamped.y, clamped.z);
                    } else {
                        stand.setPos(prevPos.x, prevPos.y, prevPos.z);
                        rolledBack = true;
                    }
                }

                if ((rolledBack && prevPos.distanceToSqr(targetPos) > 0.09)
                        || stand.position().distanceToSqr(targetPos) > 0.36) {
                    stand.sendPilotSync(false);
                }

                stand.setYRot(safeYRot);
                stand.setXRot(safeXRot);
                stand.setYHeadRot(safeYRot);
                stand.yBodyRot = safeYRot;
                stand.xRotO = safeXRot;
                stand.yRotO = safeYRot;

                player.setYRot(safeYRot);
                player.setXRot(safeXRot);
                player.setYHeadRot(safeYRot);
                player.yBodyRot = safeYRot;
                player.xRotO = safeXRot;
                player.yRotO = safeYRot;
            }
        });
    }
}
