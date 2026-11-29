package net.arna.jcraft.mixin.client;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.arna.jcraft.client.rendering.handler.JPostEffectUniforms;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.UniformValue;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Feeds per-frame dynamic UBO ring buffers ({@code Radius}, {@code Time}, {@code TintColor})
 * into JCraft's Minecraft 26.3 RenderPearl {@link PostPass} passes without modifying vanilla uniform lifetimes.
 */
@Mixin(PostPass.class)
public abstract class PostPassMixin {
    @Unique
    private final Map<String, MappableRingBuffer> jcraft$dynamicUbos = new HashMap<>();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void jcraft$initDynamicUbos(
            RenderPipeline pipeline,
            Identifier outputTargetId,
            Map<String, List<UniformValue>> uniforms,
            List<PostPass.Input> inputs,
            CallbackInfo ci
    ) {
        if (uniforms == null || uniforms.isEmpty()) {
            return;
        }
        final String passName = pipeline.getLocation().toString();
        for (String blockName : uniforms.keySet()) {
            if (JPostEffectUniforms.isDynamicBlock(blockName)) {
                int size = JPostEffectUniforms.computeBlockSize(blockName);
                this.jcraft$dynamicUbos.put(
                        blockName,
                        new MappableRingBuffer(
                                () -> passName + " JCraft Dynamic UBO [" + blockName + "]",
                                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE,
                                size
                        )
                );
            }
        }
    }

    @Inject(method = "lambda$addToFrame$1", at = @At("HEAD"))
    private void jcraft$uploadDynamicUbos(
            ResourceHandle<RenderTarget> outputHandle,
            GpuBufferSlice orthoSlice,
            Map<Identifier, ResourceHandle<RenderTarget>> targets,
            CallbackInfo ci
    ) {
        if (this.jcraft$dynamicUbos.isEmpty()) {
            return;
        }
        for (Map.Entry<String, MappableRingBuffer> entry : this.jcraft$dynamicUbos.entrySet()) {
            GpuBuffer current = entry.getValue().currentBuffer();
            try (GpuBufferSlice.MappedView mapped = current.map(false, true)) {
                Std140Builder builder = Std140Builder.intoBuffer(mapped.data());
                JPostEffectUniforms.writeDynamicBlock(entry.getKey(), builder);
            }
        }
    }

    @Redirect(
            method = "lambda$addToFrame$1",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/renderpearl/api/commands/RenderPass;setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/buffers/GpuBuffer;)V"
            )
    )
    private void jcraft$bindDynamicUniform(RenderPass renderPass, String name, GpuBuffer originalBuffer) {
        MappableRingBuffer dynamic = this.jcraft$dynamicUbos.get(name);
        renderPass.setUniform(name, dynamic != null ? dynamic.currentBuffer() : originalBuffer);
    }

    @Inject(method = "lambda$addToFrame$1", at = @At("TAIL"))
    private void jcraft$rotateDynamicUbos(
            ResourceHandle<RenderTarget> outputHandle,
            GpuBufferSlice orthoSlice,
            Map<Identifier, ResourceHandle<RenderTarget>> targets,
            CallbackInfo ci
    ) {
        if (this.jcraft$dynamicUbos.isEmpty()) {
            return;
        }
        for (MappableRingBuffer ring : this.jcraft$dynamicUbos.values()) {
            ring.rotate();
        }
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void jcraft$closeDynamicUbos(CallbackInfo ci) {
        for (MappableRingBuffer ring : this.jcraft$dynamicUbos.values()) {
            ring.close();
        }
        this.jcraft$dynamicUbos.clear();
    }
}
