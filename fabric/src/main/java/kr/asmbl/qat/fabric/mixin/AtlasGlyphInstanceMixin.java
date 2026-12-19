package kr.asmbl.qat.fabric.mixin;

import kr.asmbl.qat.fabric.QatSpriteSize;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * 글 스프라이트 한 벌의 크기 — 바닐라는 PlainTextRenderable 기본값(8 × 8 · 윗선 8)을 그대로 쓴다.
 * 이 세 값을 채우면 left · right · top · bottom 과 renderSprite 가 따라온다(top = y + 7 - ascent · 비트맵 폰트와 같은 셈).
 */
@Mixin(targets = "net.minecraft.client.gui.font.AtlasGlyphProvider$Instance")
abstract class AtlasGlyphInstanceMixin {

	@Shadow
	@Final
	private TextureAtlasSprite sprite;

	// ⚠ 이름이 PlainTextRenderable 의 기본 메서드와 같아야 덮는다 — @Unique · 접두사를 붙이지 않는다
	public float width() {
		QatSpriteSize.Size s = QatSpriteSize.of(this.sprite);
		return s == null ? 8f : s.w();
	}

	public float height() {
		QatSpriteSize.Size s = QatSpriteSize.of(this.sprite);
		return s == null ? 8f : s.h();
	}

	public float ascent() {
		QatSpriteSize.Size s = QatSpriteSize.of(this.sprite);
		return s == null ? 8f : s.ascent();
	}
}
