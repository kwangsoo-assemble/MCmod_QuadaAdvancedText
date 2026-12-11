package kr.asmbl.qat.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.asmbl.qat.fabric.QatRenderFlags;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 텍스트 디스플레이가 글을 내는 동안 표시를 세운다 — 표지판과 같은 POLYGON_OFFSET 으로 그려서 표시 방식으로는 못 가른다.
 * SubmitNodeCollectionMixin 이 이 표시를 보고 후광 글을 solid 단계에서 뺀다(표지판은 그대로 둔다).
 */
@Mixin(DisplayRenderer.TextDisplayRenderer.class)
public abstract class TextDisplayRendererMixin {

	@Inject(method = "submitInner(Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",
		at = @At("HEAD"), require = 0)
	private void qat$enter(TextDisplayEntityRenderState state, PoseStack pose, SubmitNodeCollector collector, int light, float a, CallbackInfo ci) {
		QatRenderFlags.textDisplay = true;
	}

	@Inject(method = "submitInner(Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",
		at = @At("RETURN"), require = 0)
	private void qat$leave(TextDisplayEntityRenderState state, PoseStack pose, SubmitNodeCollector collector, int light, float a, CallbackInfo ci) {
		QatRenderFlags.textDisplay = false;
	}
}
