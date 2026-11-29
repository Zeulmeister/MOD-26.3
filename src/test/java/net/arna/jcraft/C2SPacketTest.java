package net.arna.jcraft;

import dev.architectury.networking.NetworkManager;
import dev.architectury.utils.Env;
import net.arna.jcraft.common.network.c2s.StandRotationPacket;
import net.arna.jcraft.common.network.c2s.VariantInputPacket;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class C2SPacketTest {
    private static class Context implements NetworkManager.PacketContext {
        final List<Runnable> queued = new ArrayList<>();

        @Override public void queue(Runnable task) { queued.add(task); }
        @Override public Player getPlayer() { throw new AssertionError("Player accessed before dispatch"); }
        @Override public Env getEnvironment() { return Env.SERVER; }
        @Override public RegistryAccess registryAccess() { return RegistryAccess.EMPTY; }
    }

    @ParameterizedTest
    @CsvSource({"false,false,0", "true,false,1", "false,true,2", "true,true,3"})
    void variantInputEncodesFlagsAndQueuesOneUpdate(boolean aerial, boolean crouch, int flags) {
        var context = new Context();
        FriendlyByteBuf buf = VariantInputPacket.write(aerial, crouch);
        try {
            assertEquals(flags, buf.getUnsignedByte(buf.readerIndex()));
            VariantInputPacket.handle(buf, context);
            assertEquals(0, buf.readableBytes());
            assertEquals(1, context.queued.size());
            VariantInputPacket.handle(buf, context);
            assertEquals(1, context.queued.size());
        } finally {
            buf.release();
        }
    }

    @Test
    void rotationHandlerQueuesOnlyCompleteFiniteTransforms() {
        var context = new Context();
        FriendlyByteBuf valid = StandRotationPacket.write(1, 64, -2, 45, -30);
        FriendlyByteBuf invalid = StandRotationPacket.write(Double.NaN, 64, -2, 45, -30);
        try {
            StandRotationPacket.handle(new FriendlyByteBuf(valid.slice(0, 31)), context);
            StandRotationPacket.handle(invalid, context);
            assertTrue(context.queued.isEmpty());
            StandRotationPacket.handle(valid, context);
            assertEquals(1, context.queued.size());
            assertEquals(0, valid.readableBytes());
        } finally {
            invalid.release();
            valid.release();
        }
    }
}
