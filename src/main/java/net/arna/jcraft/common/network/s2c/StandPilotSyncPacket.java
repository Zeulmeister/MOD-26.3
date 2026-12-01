package net.arna.jcraft.common.network.s2c;

import io.netty.buffer.Unpooled;
import net.arna.jcraft.api.registry.JPacketRegistry;
import net.arna.jcraft.api.stand.StandEntity;
import net.arna.jcraft.common.network.JNetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * Reconciles a piloted Stand's authoritative server position (and optionally rotation) back to the controlling client
 * after collision rollbacks, range clamping, pilot entry, or Stand-local teleports.
 */
public final class StandPilotSyncPacket {
    private StandPilotSyncPacket() {}

    public static FriendlyByteBuf write(final int standEntityId, final double x, final double y, final double z,
                                        final boolean syncRot, final float yRot, final float xRot) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(standEntityId);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeBoolean(syncRot);
        if (syncRot) {
            buf.writeFloat(yRot);
            buf.writeFloat(xRot);
        }
        return buf;
    }

    public static void send(final ServerPlayer player, final StandEntity<?, ?> stand, final boolean syncRot) {
        if (player == null || stand == null) {
            return;
        }
        JNetwork.sendToPlayer(player, JPacketRegistry.S2C_STAND_PILOT_SYNC,
                write(stand.getId(), stand.getX(), stand.getY(), stand.getZ(), syncRot, stand.getYRot(), stand.getXRot()));
    }
}
