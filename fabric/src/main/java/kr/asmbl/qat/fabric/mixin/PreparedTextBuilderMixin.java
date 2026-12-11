package kr.asmbl.qat.fabric.mixin;

import com.mojang.blaze3d.font.GlyphInfo;
import kr.asmbl.qat.fabric.QatGlyph;
import kr.asmbl.qat.fabric.QatOutline;
import kr.asmbl.qat.fabric.QatResolved;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.EmptyArea;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 글자 하나를 줄에 놓는 자리 — 효과 글(insertion 이 «qat:»)만 통째로 대신한다(plan 3-1).
 * 바닐라 accept 를 옮겨 적되 ① 글리프를 QatGlyph 로 감싸고 ② 폭 · 밑줄 · 취소선에 크기 · 자리를 건다.
 * GUI · 표지판 · 텍스트 디스플레이 · 지도 · Figura TextTask 가 모두 이 자리를 지난다.
 */
@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
abstract class PreparedTextBuilderMixin {

	@Shadow
	public float x;
	@Shadow
	public float y;
	@Shadow
	@Final
	private boolean includeEmpty;
	@Shadow
	@Final
	Font this$0;

	/** 바로 앞 accept(int, Style, int) 가 받은 코드포인트 */
	@Unique
	private int qat$cp;

	@Shadow
	private void markBackground(float x, float y, float advance) {
		throw new AssertionError();
	}

	@Shadow
	private void addGlyph(TextRenderable.Styled glyph) {
		throw new AssertionError();
	}

	@Shadow
	private void addEffect(TextRenderable effect) {
		throw new AssertionError();
	}

	@Shadow
	private void addEmptyGlyph(EmptyArea area) {
		throw new AssertionError();
	}

	@Shadow
	private int getTextColor(TextColor color) {
		throw new AssertionError();
	}

	@Shadow
	private int getShadowColor(Style style, int textColor) {
		throw new AssertionError();
	}

	@Inject(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", at = @At("HEAD"))
	private void qat$rememberCodepoint(int pos, Style style, int cp, CallbackInfoReturnable<Boolean> cir) {
		this.qat$cp = cp;
	}

	@Inject(method = "accept(ILnet/minecraft/network/chat/Style;Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;)Z",
		at = @At("HEAD"), cancellable = true)
	private void qat$accept(int pos, Style style, BakedGlyph glyph, CallbackInfoReturnable<Boolean> cir) {
		QatResolved r = QatResolved.of(((StyleAccessor) (Object) style).qat$insertion());
		if (r == null) {
			return;
		}
		GlyphInfo info = glyph.info();
		boolean bold = style.isBold();
		int color = getTextColor(style.getColor());
		int shadowColor = getShadowColor(style, color);
		float s = r.scale;
		float adv = QatResolved.advance(info.getAdvance(bold), s);
		float effectLeft = pos == 0 ? this.x - 1f : this.x;
		float shadowOffset = info.getShadowOffset();
		float boldOffset = bold ? info.getBoldOffset() : 0f;

		TextRenderable.Styled g = glyph.createGlyph(this.x, this.y, color, shadowColor, style, boldOffset, shadowOffset);
		if (g != null) {
			// 순번은 바닐라가 주는 글자 자리(pos) — 테두리 8벌이 같은 순번을 받는다(그린 차례로 세면 벌마다 달라 제각각 움직인다)
			// 위상 x 는 테두리 벌의 밀림을 뺀 자리
			float phaseX = this.x - QatOutline.dx * shadowOffset;
			addGlyph(new QatGlyph(g, r, pos, qat$cp, this.x, this.y, phaseX, glyph, color, shadowColor, boldOffset, shadowOffset));
		} else if (includeEmpty) {
			addEmptyGlyph(new EmptyArea(this.x, this.y, adv, 7.0f, 9.0f, style));
		}
		markBackground(this.x, this.y, adv);

		// 밑줄 · 취소선 — 글자의 크기(기준선 맞춤) · 자리를 똑같이 건다 · 두께도 크기 배(plan 3-4)
		if (style.isStrikethrough() || style.isUnderlined()) {
			EffectGlyph fx = ((FontAccessor) this$0).qat$provider().effect();
			float right = this.x + adv;
			if (style.isStrikethrough()) {
				addEffect(fx.createEffect(effectLeft, lineY(this.y + 4.5f - 1f, r), right, lineY(this.y + 4.5f, r),
					0.01f, color, shadowColor, shadowOffset * s));
			}
			if (style.isUnderlined()) {
				addEffect(fx.createEffect(effectLeft, lineY(this.y + 9.0f - 1f, r), right, lineY(this.y + 9.0f, r),
					0.01f, color, shadowColor, shadowOffset * s));
			}
		}
		this.x += adv;
		cir.setReturnValue(true);
	}

	@Unique
	private float lineY(float v, QatResolved r) {
		float ay = this.y + QatGlyph.BASELINE;
		return ay + (v - ay) * r.scale + r.offset;
	}
}
