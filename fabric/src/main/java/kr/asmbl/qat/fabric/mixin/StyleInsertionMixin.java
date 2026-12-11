package kr.asmbl.qat.fabric.mixin;

import kr.asmbl.qat.common.QatSpecCodec;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shift + 클릭 삽입 · 손가락 커서는 getInsertion() 만 본다 → 효과 부분을 떼고 원래 삽입 글만 낸다.
 * 원래 글이 없으면 null — 바닐라처럼 커서도 안 바뀐다(plan 3-9 · 시나리오 4b).
 * 직렬화 · equals · with* 는 필드를 바로 읽으므로 효과 정보는 그대로 남는다.
 */
@Mixin(Style.class)
abstract class StyleInsertionMixin {

	@Inject(method = "getInsertion", at = @At("RETURN"), cancellable = true)
	private void qat$stripEffects(CallbackInfoReturnable<String> cir) {
		String v = cir.getReturnValue();
		if (QatSpecCodec.isQat(v)) {
			cir.setReturnValue(QatSpecCodec.original(v));
		}
	}
}
