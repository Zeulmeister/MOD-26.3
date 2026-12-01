package net.arna.jcraft.common.network;

import dev.architectury.networking.NetworkManager;
import net.arna.jcraft.api.stand.StandEntity;
import net.arna.jcraft.common.util.JUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class RemoteStandInteractPacket {

    public static void handle(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        context.queue(() -> {
            if (!(context.getPlayer() instanceof ServerPlayer serverPlayer)
                    || !serverPlayer.isAlive()
                    || serverPlayer.isSpectator()
                    || !JUtils.canAct(serverPlayer)) {
                return;
            }

            StandEntity<?, ?> stand = JUtils.getStand(serverPlayer);
            if (stand == null || !stand.isAlive() || !stand.isRemoteAndControllable()) {
                return;
            }
            ServerLevel world = serverPlayer.level();

            Vec3 eyePos = stand.getEyePosition();

            BlockHitResult hitResult = world.clip(
                    new ClipContext(
                            eyePos,
                            eyePos.add(stand.getAimLookAngle().scale(5.0)),
                            ClipContext.Block.OUTLINE,
                            ClipContext.Fluid.NONE,
                            stand
                    )
            );

            if (hitResult.getType() != HitResult.Type.BLOCK) {
                return;
            }
            BlockPos hitPos = hitResult.getBlockPos();
            if (!world.isLoaded(hitPos) || !world.mayInteract(serverPlayer, hitPos)) {
                return;
            }

            InteractionResult res = world.getBlockState(hitPos).useWithoutItem(world, serverPlayer, hitResult);
            if (res.consumesAction()) {
                stand.wantToBlock = false;
                stand.blocking = false;
            }
        });
    }
}
