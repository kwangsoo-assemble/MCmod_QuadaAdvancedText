package kr.asmbl.qat.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.font.GlyphInfo;
import kr.asmbl.qat.fabric.QatOutline;
import kr.asmbl.qat.fabric.QatResolved;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 빛나는 표지판 테두리(prepare8xTextOutline) — 같은 글을 상하좌우 8벌 겹쳐 그린다.
 * ① 벌마다 글자 자리를 바닐라 폭으로 쌓는다 → 효과 글의 크기를 건 폭으로 바꾼다(본문과 자리가 맞게)
 * ② 지금 그리는 벌의 밀림(dx)을 QatOutline 에 알린다 → 효과 위상은 밀림을 뺀 x 로 계산(8벌이 함께 움직이게)
 */
@Mixin(Font.class)
abstract class FontOutlineMixin {

	@WrapOperation(method = "lambda$prepare8xTextOutline$0",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/font/GlyphInfo;getAdvance(Z)F"))
	private float qat$scaledOutlineAdvance(GlyphInfo info, boolean bold, Operation<Float> original,
										   @Local(argsOnly = true) Style style) {
		float v = original.call(info, bold);
		QatResolved r = QatResolved.of(((StyleAccessor) (Object) style).qat$insertion());
		return r == null ? v : QatResolved.advance(v, r.scale);
	}

	@Inject(method = "lambda$prepare8xTextOutline$0", at = @At("HEAD"))
	private void qat$outlineBegin(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true, ordinal = 0) int dx) {
		QatOutline.dx = dx;
	}

	@Inject(method = "lambda$prepare8xTextOutline$0", at = @At("RETURN"))
	private void qat$outlineEnd(CallbackInfoReturnable<Boolean> cir) {
		QatOutline.dx = 0;
	}
}
