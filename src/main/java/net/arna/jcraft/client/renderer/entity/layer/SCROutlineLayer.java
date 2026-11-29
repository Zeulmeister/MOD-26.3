package net.arna.jcraft.client.renderer.entity.layer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.arna.jcraft.client.util.JAzRenderAccess;

import lombok.NonNull;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import net.arna.jcraft.JCraft;
import net.arna.jcraft.common.entity.stand.ChariotRequiemEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

@Environment(EnvType.CLIENT)
public class SCROutlineLayer extends AbstractRenderLayer<ChariotRequiemEntity> {
    private static final List<Identifier> SKINS = IntStream.range(0, 4).mapToObj(
            i -> JCraft.id("textures/entity/stands/chariot_requiem/outline" + i + ".png")).toList();

    @Override
    public void render(final @NonNull AzRendererPipelineContext<UUID, ChariotRequiemEntity> pc) {
        final int skinIndex = Mth.clamp(pc.animatable().getSkin(), 0, SKINS.size() - 1);
        final RenderType cameo = RenderTypes.eyes(SKINS.get(skinIndex));
        pc.setRenderType(cameo);
        pc.setVertexConsumer(pc.multiBufferSource().getBuffer(cameo));
        pc.setPackedLight(LightCoordsUtil.FULL_BRIGHT);
        pc.setPackedOverlay(OverlayTexture.NO_OVERLAY);
        JAzRenderAccess.setRenderColorRgb(pc, 1f, 1f, 1f);
        JAzRenderAccess.setAlpha(pc, 1f);
        pc.rendererPipeline().reRender(pc);
    }

}
