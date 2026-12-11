package kr.asmbl.qat.fabric.mixin;

import kr.asmbl.qat.fabric.QatResolved;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * 폭을 재는 함수에도 같은 크기를 건다(plan 3-3) — 줄바꿈 · 가운데 맞춤 · 텍스트 디스플레이 배경 · 툴팁 상자 ·
 * 클릭 범위가 모두 Font.width → StringSplitter 를 쓰므로, 여기를 감싸야 accept 의 다음 글자 자리와 같은 폭을 본다.
 */
@Mixin(Font.class)
abstract class FontSplitterMixin {

	@ModifyArg(method = "<init>", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/StringSplitter;<init>(Lnet/minecraft/client/StringSplitter$WidthProvider;)V"))
	private StringSplitter.WidthProvider qat$scaledWidth(StringSplitter.WidthProvider vanilla) {
		return (cp, style) -> {
			float w = vanilla.getWidth(cp, style);
			QatResolved r = QatResolved.of(((StyleAccessor) (Object) style).qat$insertion());
			return r == null ? w : QatResolved.advance(w, r.scale);
		};
	}
}
