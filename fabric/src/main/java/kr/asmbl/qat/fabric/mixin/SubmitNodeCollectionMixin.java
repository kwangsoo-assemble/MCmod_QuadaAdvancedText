package kr.asmbl.qat.fabric.mixin;

import kr.asmbl.qat.common.QatShadowSpec;
import kr.asmbl.qat.fabric.QatRenderFlags;
import kr.asmbl.qat.fabric.QatResolved;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 후광이 든 글은 «불투명 글» 단계로 보내지 않는다.
 * 바닐라는 글자색 알파 255 · 글 배경 없음이면 solid 단계(OIT 없음 · 깊이 씀)로 보낸다 — 텍스트 디스플레이 배경은 따로 제출돼서
 * 후광이 붙은 글도 solid 로 가고, 넓은 반투명 후광이 깊이를 써서 뒤에 늦게 그려지는 유리 · 물을 가렸다.
 * 반투명 글 단계는 «향상된 투명도» 가 켜져 있으면 OIT 다.
 * 테두리 · 그림자 겹은 불투명이라 그대로 둔다(OIT 에 넣으면 겹끼리 비쳐 섞인다).
 * 표지판(POLYGON_OFFSET)도 그대로 둔다 — OIT 단계 파이프라인은 깊이 밀기를 안 해서 글이 나무판과 깊이 다툼으로 빗금이 된다.
 * 텍스트 디스플레이도 POLYGON_OFFSET 이라 표시 방식으로는 표지판과 못 가른다 — TextDisplayRendererMixin 이 세운 표시로 가른다.
 */
@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionMixin {
	// canRenderAsSolid 는 표시 방식을 안 받는다 — 바로 앞 submitTextPart 에서 적어 둔다(렌더 스레드 하나)
	@Unique
	private static Font.DisplayMode qat$lastMode = Font.DisplayMode.NORMAL;
	@Unique
	private static boolean qat$lastDisplay;

	@Inject(method = "submitTextPart", at = @At("HEAD"), require = 0)
	private void qat$mode(PoseStack pose, Font.DisplayMode mode, int light, TextFeatureRenderer.Content content, CallbackInfo ci) {
		qat$lastMode = mode;
		qat$lastDisplay = QatRenderFlags.textDisplay;
	}

	@Inject(method = "canRenderAsSolid", at = @At("HEAD"), cancellable = true, require = 0)
	private static void qat$glowNotSolid(TextFeatureRenderer.Content content, CallbackInfoReturnable<Boolean> cir) {
		if ((qat$lastMode == Font.DisplayMode.NORMAL || qat$lastDisplay) && content instanceof TextFeatureRenderer.Content.Text text && qat$hasGlow(text)) {
			cir.setReturnValue(false);
		}
	}

	@Unique
	private static boolean qat$hasGlow(TextFeatureRenderer.Content.Text text) {
		boolean[] found = {false};
		text.string().accept((index, style, codePoint) -> {
			QatResolved r = QatResolved.of(((StyleAccessor) (Object) style).qat$insertion());
			if (r != null && r.shadow != null && r.shadow.kind == QatShadowSpec.Kind.GLOW) {
				found[0] = true;
				return false;
			}
			return true;
		});
		return found[0];
	}
}
