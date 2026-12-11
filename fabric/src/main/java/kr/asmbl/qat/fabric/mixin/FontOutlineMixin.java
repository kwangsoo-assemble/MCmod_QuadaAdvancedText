package kr.asmbl.qat.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.font.GlyphInfo;
import kr.asmbl.qat.fabric.QatConfig;
import kr.asmbl.qat.fabric.QatOutline;
import kr.asmbl.qat.fabric.QatResolved;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 빛나는 표지판 테두리(prepare8xTextOutline) — 같은 글을 상하좌우 8벌 겹쳐 그린다. 바닐라 · Figura TextTask 테두리가 다 지난다.
 * ① 미는 거리를 그 글자의 도트 1칸으로(M86 흡수 · 설계 3-8 — 한글 테두리 틈)
 * ② 벌마다 글자 자리를 바닐라 폭으로 쌓는다 → 효과 글의 크기를 건 폭으로 바꾼다(본문과 자리가 맞게)
 * ③ 지금 벌의 밀림을 QatOutline 에 알린다 → 효과 위상은 밀림을 뺀 x 로 계산(8벌이 함께 움직이게)
 * 람다 이름은 판마다 바뀔 수 있어 모두 require = 0 — 못 찾으면 그 기능만 빠진다.
 */
@Mixin(Font.class)
abstract class FontOutlineMixin {

	@WrapOperation(method = "lambda$prepare8xTextOutline$0", require = 0,
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/font/GlyphInfo;getAdvance(Z)F"))
	private float qat$scaledOutlineAdvance(GlyphInfo info, boolean bold, Operation<Float> original,
										   @Local(argsOnly = true) Style style) {
		float v = original.call(info, bold);
		QatResolved r = QatResolved.of(((StyleAccessor) (Object) style).qat$insertion());
		return r == null ? v : QatResolved.advance(v, r.scale);
	}

	@WrapOperation(method = "lambda$prepare8xTextOutline$0", require = 0,
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/font/GlyphInfo;getShadowOffset()F", ordinal = 0))
	private float qat$outlineOffsetX(GlyphInfo info, Operation<Float> original, @Local BakedGlyph glyph,
									 @Local(argsOnly = true, ordinal = 0) int dx) {
		float v = QatConfig.signGlowFixOn() ? QatOutline.fixedOffset(original.call(info), glyph) : original.call(info);
		QatOutline.offX = dx * v;
		return v;
	}

	@WrapOperation(method = "lambda$prepare8xTextOutline$0", require = 0,
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/font/GlyphInfo;getShadowOffset()F", ordinal = 1))
	private float qat$outlineOffsetY(GlyphInfo info, Operation<Float> original, @Local BakedGlyph glyph) {
		return QatConfig.signGlowFixOn() ? QatOutline.fixedOffset(original.call(info), glyph) : original.call(info);
	}

	@Inject(method = "lambda$prepare8xTextOutline$0", at = @At("HEAD"), require = 0)
	private void qat$outlineBegin(CallbackInfoReturnable<Boolean> cir) {
		QatOutline.active = true;
		QatOutline.offX = 0f;
	}

	@Inject(method = "lambda$prepare8xTextOutline$0", at = @At("RETURN"), require = 0)
	private void qat$outlineEnd(CallbackInfoReturnable<Boolean> cir) {
		QatOutline.active = false;
		QatOutline.offX = 0f;
	}
}
