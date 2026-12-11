package kr.asmbl.qat.fabric.mixin;

import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import kr.asmbl.qat.fabric.QatGlowAtlas;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 글꼴 아틀라스가 바뀌는 때를 후광 굽기에 알린다 — 글자가 새로 올라가면 다시 읽어야 하고, 닫히면(리소스 리로드) 구운 것을 버려야 한다.
 * 못 붙어도 글은 그려진다(require = 0) — 그때는 새 글자의 후광이 늦게 뜨거나 안 뜬다.
 */
@Mixin(FontTexture.class)
public class FontTextureMixin {

	@Inject(method = "add", at = @At("RETURN"), require = 0)
	private void qat$added(GlyphInfo info, GlyphBitmap bitmap, CallbackInfoReturnable<BakedSheetGlyph> cir) {
		if (cir.getReturnValue() != null) {
			QatGlowAtlas.fontChanged();
		}
	}

	@Inject(method = "close", at = @At("HEAD"), require = 0)
	private void qat$closed(CallbackInfo ci) {
		QatGlowAtlas.invalidateAll();
	}
}
