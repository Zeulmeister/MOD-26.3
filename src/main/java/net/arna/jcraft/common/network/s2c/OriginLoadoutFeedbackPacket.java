package net.arna.jcraft.common.network.s2c;

import io.netty.buffer.Unpooled;
import net.arna.jcraft.api.registry.JPacketRegistry;
import net.arna.jcraft.common.network.JNetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * Synchronizes authoritative Origin Arsenal combat-lock status and explicit server
 * acceptance/rejection feedback for combat-affecting loadout swaps.
 */
public final class OriginLoadoutFeedbackPacket {
    public static final int STATUS_APPLIED = 0;
    public static final int STATUS_REJECTED_COMBAT = 1;
    public static final int STATUS_REJECTED_OTHER = 2;
    public static final int STATUS_COMBAT_STATE = 3;

    private OriginLoadoutFeedbackPacket() {}

    public static void sendApplied(final ServerPlayer player) {
        send(player, STATUS_APPLIED, false);
    }

    public static void sendRejected(final ServerPlayer player, final boolean combat) {
        send(player, combat ? STATUS_REJECTED_COMBAT : STATUS_REJECTED_OTHER, combat);
    }

    public static void sendCombatState(final ServerPlayer player, final boolean inCombat) {
        send(player, STATUS_COMBAT_STATE, inCombat);
    }

    private static void send(final ServerPlayer player, final int status, final boolean flag) {
        if (player == null) {
            return;
        }
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(status);
        buf.writeBoolean(flag);
        JNetwork.sendToPlayer(player, JPacketRegistry.S2C_ORIGIN_LOADOUT_FEEDBACK, buf);
    }
}
