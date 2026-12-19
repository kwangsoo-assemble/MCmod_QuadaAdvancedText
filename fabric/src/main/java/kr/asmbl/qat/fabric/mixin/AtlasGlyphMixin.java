package kr.asmbl.qat.fabric.mixin;

import com.mojang.blaze3d.font.GlyphInfo;
import kr.asmbl.qat.fabric.QatSpriteSize;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 글 스프라이트 글리프의 전진폭 — 바닐라는 늘 8 · 리소스팩이 고른 스프라이트는 그림 폭 + 1(QatSpriteSize) */
@Mixin(targets = "net.minecraft.client.gui.font.AtlasGlyphProvider$1")
abstract class AtlasGlyphMixin {

	@Shadow
	@Final
	TextureAtlasSprite val$sprite;

	@Inject(method = "info", at = @At("HEAD"), cancellable = true)
	private void qat$spriteAdvance(CallbackInfoReturnable<GlyphInfo> cir) {
		QatSpriteSize.Size s = QatSpriteSize.of(this.val$sprite);
		if (s != null) {
			cir.setReturnValue(s.info());
		}
	}
}
