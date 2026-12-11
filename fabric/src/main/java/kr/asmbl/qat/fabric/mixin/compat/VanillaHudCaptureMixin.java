package kr.asmbl.qat.fabric.mixin.compat;

import kr.asmbl.qat.fabric.QatResolved;
import kr.asmbl.qat.fabric.mixin.StyleAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * VanillaHUD(Polyfrost) 호환 — HudCapture.text 는 HUD 글(타이틀 · 액션바 · 스코어보드 …)을 가로채
 * 자기 폰트 렌더러로 다시 그린다. 그러면 글리프 단계를 거치지 않아 효과가 사라진다.
 * 효과 글이 든 줄만 false(«가로채지 않음»)를 돌려줘 바닐라 그리기로 넘긴다 — 포즈(크기 · 자리)는 그대로 먹는다.
 * VanillaHUD 가 없으면 @Pseudo + require 0 으로 조용히 건너뛴다.
 */
@Pseudo
@Mixin(targets = "org.polyfrost.vanillahud.render.HudCapture", remap = false)
public abstract class VanillaHudCaptureMixin {

	@Inject(method = "text(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/util/FormattedCharSequence;IIIZ)Z",
			at = @At("HEAD"), cancellable = true, require = 0)
	private static void qat$skipEffectText(GuiGraphicsExtractor g, FormattedCharSequence text, int x, int y, int color,
										   boolean shadow, CallbackInfoReturnable<Boolean> cir) {
		boolean[] found = {false};
		text.accept((index, style, cp) -> {
			if (QatResolved.of(((StyleAccessor) (Object) style).qat$insertion()) != null) {
				found[0] = true;
				return false;
			}
			return true;
		});
		if (found[0]) {
			cir.setReturnValue(false);
		}
	}
}
