package kr.asmbl.qat.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.font.GlyphInfo;
import kr.asmbl.qat.common.QatCodeEffect;
import kr.asmbl.qat.common.QatReveal;
import kr.asmbl.qat.common.QatShadowSpec;
import kr.asmbl.qat.fabric.QatClock;
import kr.asmbl.qat.fabric.QatStarts;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.SingleThreadedRandomSource;
import java.util.IdentityHashMap;
import kr.asmbl.qat.fabric.QatConfig;
import kr.asmbl.qat.fabric.QatGlowAtlas;
import kr.asmbl.qat.fabric.QatGlyph;
import kr.asmbl.qat.fabric.QatOutline;
import kr.asmbl.qat.fabric.QatPerf;
import kr.asmbl.qat.fabric.QatResolved;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.EmptyArea;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.FontDescription;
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
	@Final
	private java.util.List<TextRenderable.Styled> glyphs;

	/** 이 글에 넣은 후광 수 — 후광은 글리프 목록 맨 앞에 차례로 모은다 */
	@Unique
	private int qat$glowCount;

	/** 타자기 · 난독화 풀기 — 이 빌더(글 하나) 안 효과 글마다 센 차례 · 몫 */
	@Unique
	private IdentityHashMap<String, QatStarts.Run> qat$runs;

	/** 무작위 글자 고르기 — 렌더 스레드에서만 · 글자마다 씨앗을 다시 건다 */
	@Unique
	private static final SingleThreadedRandomSource QAT_RNG = new SingleThreadedRandomSource(0L);

	@Shadow
	private void markSize(float left, float top, float right, float bottom) {
		throw new AssertionError();
	}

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

	/** 글 안 스프라이트(아틀라스 그림 · 플레이어 머리)는 그림자를 정하지 않았으면 그리지 않는다 — QAT 길도 이 함수를 부른다 */
	@Inject(method = "getShadowColor", at = @At("HEAD"), cancellable = true)
	private void qat$spriteShadow(Style style, int textColor, CallbackInfoReturnable<Integer> cir) {
		if (!QatConfig.spriteShadowOffOn() || style.getShadowColor() != null) {
			return;
		}
		FontDescription font = style.getFont();
		if (!(font instanceof FontDescription.AtlasSprite) && !(font instanceof FontDescription.PlayerSprite)) {
			return;
		}
		QatResolved r = QatResolved.of(((StyleAccessor) (Object) style).qat$insertion());
		if (r == null || !r.spec.shadowGiven()) {
			cir.setReturnValue(0);
		}
	}

	@Inject(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", at = @At("HEAD"))
	private void qat$rememberCodepoint(int pos, Style style, int cp, CallbackInfoReturnable<Boolean> cir) {
		this.qat$cp = cp;
	}

	/** 효과 없는 글(바닐라 길)도 그림자 · 굵게 덧그림을 글자 도트 1칸에 붙인다 — 밑줄 · 취소선 그림자도 같은 값 · 글 폭(advance)은 바닐라 그대로 */
	@WrapOperation(method = "accept(ILnet/minecraft/network/chat/Style;Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;)Z", require = 0,
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/font/GlyphInfo;getShadowOffset()F"))
	private float qat$vanillaShadowOffset(GlyphInfo info, Operation<Float> original, @Local(argsOnly = true) BakedGlyph glyph) {
		return QatOutline.dotOffset(original.call(info), glyph);
	}

	@WrapOperation(method = "accept(ILnet/minecraft/network/chat/Style;Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;)Z", require = 0,
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/font/GlyphInfo;getBoldOffset()F"))
	private float qat$vanillaBoldOffset(GlyphInfo info, Operation<Float> original, @Local(argsOnly = true) BakedGlyph glyph) {
		return QatOutline.dotOffset(original.call(info), glyph);
	}

	@Inject(method = "accept(ILnet/minecraft/network/chat/Style;Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;)Z",
		at = @At("HEAD"), cancellable = true)
	private void qat$accept(int pos, Style style, BakedGlyph glyph, CallbackInfoReturnable<Boolean> cir) {
		if (!QatPerf.active) {
			qat$place(pos, style, glyph, cir);
			return;
		}
		long t0 = QatPerf.start();
		boolean placed = qat$place(pos, style, glyph, cir);
		QatPerf.accept(t0, placed);
	}

	/** 효과 글이면 대신 놓고 true · 아니면 아무것도 안 하고 false(바닐라가 놓는다) */
	@Unique
	private boolean qat$place(int pos, Style style, BakedGlyph glyph, CallbackInfoReturnable<Boolean> cir) {
		String insertion = ((StyleAccessor) (Object) style).qat$insertion();
		QatResolved r = QatResolved.of(insertion);
		if (r == null) {
			return false;
		}
		// 폭 · 그림자 자리는 늘 진짜 글자 것 — 무작위 글자로 바꿔도 줄 폭이 안 흔들린다
		GlyphInfo info = glyph.info();
		boolean hidden = false;
		if (r.typewriter != null || r.scramble != null) {
			BakedGlyph shown = qat$reveal(insertion, r, pos, style, glyph, info);
			hidden = shown == null;
			if (shown != null) {
				glyph = shown;
			}
		}
		boolean bold = style.isBold();
		int color = getTextColor(style.getColor());
		int shadowColor = getShadowColor(style, color);
		float s = r.scale;
		float adv = QatResolved.advance(info.getAdvance(bold), s);
		float effectLeft = pos == 0 ? this.x - 1f : this.x;
		float shadowOffset = QatOutline.dotOffset(info.getShadowOffset(), glyph);
		float boldOffset = bold ? QatOutline.dotOffset(info.getBoldOffset(), glyph) : 0f;

		boolean outlinePass = QatOutline.active;
		QatShadowSpec sh = outlinePass ? null : r.shadow;
		int fxShadow = sh == null ? 0 : qat$shadowAxisColor(sh, style, color);
		TextRenderable.Styled g = hidden ? null : glyph.createGlyph(this.x, this.y, color, shadowColor, style, boldOffset, shadowOffset);
		if (g != null) {
			// 순번은 바닐라가 주는 글자 자리(pos) — 테두리 8벌이 같은 순번을 받는다(그린 차례로 세면 벌마다 달라 제각각 움직인다)
			// 위상 x 는 테두리 벌의 밀림을 뺀 자리
			float phaseX = this.x - QatOutline.offX;
			QatGlyph qg = new QatGlyph(g, r, pos, qat$cp, this.x, this.y, phaseX, glyph, color, shadowColor, boldOffset, shadowOffset,
				fxShadow, outlinePass);
			float glowR = Math.min(sh == null ? 0f : sh.r, QatConfig.glowMaxRadius);
			if (sh != null && sh.kind == QatShadowSpec.Kind.GLOW && fxShadow != 0 && glowR > 0f && glyph instanceof BakedSheetGlyph) {
				QatGlowAtlas.Entry glow = QatGlowAtlas.request((BakedSheetGlyphAccessor) (Object) glyph, g.textureView(), glowR, sh.soft);
				if (glow != null) {
					// 후광은 모든 본문보다 먼저 — GUI 는 목록 차례대로 그려서, 뒤에 두면 이웃 글자 본문을 덮는다
					TextRenderable.Styled gg = qg.glowGlyph(glow, this.qat$glowCount);
					this.glyphs.add(Math.min(this.qat$glowCount++, this.glyphs.size()), gg);
					markSize(gg.left(), gg.top(), gg.right(), gg.bottom());
				}
			}
			addGlyph(qg);
		} else if (includeEmpty) {
			addEmptyGlyph(new EmptyArea(this.x, this.y, adv, 7.0f, 9.0f, style));
		}
		markBackground(this.x, this.y, adv);

		// 밑줄 · 취소선 — 글자의 크기(기준선 맞춤) · 자리를 똑같이 건다 · 두께도 크기 배(plan 3-4) · 타자기가 아직 안 친 글자에는 긋지 않는다
		if (!hidden && (style.isStrikethrough() || style.isUnderlined())) {
			EffectGlyph fx = ((FontAccessor) this$0).qat$provider().effect();
			float right = this.x + adv;
			// 그림자 축이 있으면 바닐라 대각 그림자 대신 축 모양을 선에도 건다(설계 3-4 · 1.21.8 처럼 선만 그림자 없이 뜨지 않게)
			int lineShadow = sh == null ? shadowColor : 0;
			int lineFx = fxShadow;
			int lineColor = color;
			// 염색 — 선은 한 색 사각형이라 선 가운데 색 하나 · 그림자가 본문 ¼ 이면 같이 따른다
			if (r.dye != null && !outlinePass) {
				int rgb = r.dye.rgb(QatClock.seconds(), (effectLeft + right) * 0.5f - QatOutline.offX, this.y + 4.5f, 0.5f, 3, color);
				lineColor = (color & 0xFF000000) | rgb;
				if (style.getShadowColor() == null) {
					int q = (rgb >> 2) & 0x3F3F3F;
					lineShadow = lineShadow == 0 ? 0 : (lineShadow & 0xFF000000) | q;
					lineFx = lineFx == 0 || sh.hasColor ? lineFx : (lineFx & 0xFF000000) | q;
				}
			}
			if (style.isStrikethrough()) {
				qat$line(fx, effectLeft, right, this.y + 4.5f - 1f, this.y + 4.5f, r, sh, lineFx, lineColor, lineShadow, shadowOffset * s);
			}
			if (style.isUnderlined()) {
				qat$line(fx, effectLeft, right, this.y + 9.0f - 1f, this.y + 9.0f, r, sh, lineFx, lineColor, lineShadow, shadowOffset * s);
			}
		}
		this.x += adv;
		cir.setReturnValue(true);
		return true;
	}

	/**
	 * 타자기 · 난독화 풀기 — 이 글자를 무엇으로 그리나. null = 아직 안 친 글자(자리 · 배경만 차지) · 아니면 진짜 글자나 같은 폭 무작위 글자.
	 * 시작 시각은 insertion 객체마다(QatStarts) · 차례는 이 빌더 안 효과 글에서 센다(글자 자리마다 한 번).
	 */
	@Unique
	private BakedGlyph qat$reveal(String insertion, QatResolved r, int pos, Style style, BakedGlyph glyph, GlyphInfo info) {
		double now = QatClock.seconds();
		QatStarts.State st = QatStarts.of(insertion, now);
		if (this.qat$runs == null) {
			this.qat$runs = new IdentityHashMap<>();
		}
		QatStarts.Run run = this.qat$runs.computeIfAbsent(insertion, k -> new QatStarts.Run());
		QatCodeEffect.Bound tw = r.typewriter, sc = r.scramble;
		float[] slot = QatStarts.slot(run, st, pos, this.qat$cp, tw == null || tw.pause);
		int k = (int) slot[0];
		double elapsed = now - st.t0;
		double since = 0;
		if (tw != null) {
			since = QatReveal.sinceTyped(elapsed, slot[1], st.units, tw.cps, tw.delay, tw.loop);
			if (since < 0) {
				return null;
			}
		}
		if (sc == null || this.qat$cp == ' ') {
			return glyph;
		}
		boolean real = tw != null ? QatReveal.realAfterTyped(since, sc.hold, sc.reveal)
			: QatReveal.real(elapsed, QatReveal.rank(sc.order, k, st.count), st.count, sc.cps, sc.delay, sc.loop, sc.reveal);
		if (real) {
			return glyph;
		}
		// 바닐라 §k 와 같은 함수(같은 폭 글자 목록에서 고른다) · 씨앗을 걸음 · 차례로 정해 테두리 8벌 · 그림자가 같은 글자를 고른다
		QAT_RNG.setSeed(QatReveal.seed(now, sc.rate, k));
		GlyphSource src = ((FontAccessor) this$0).qat$provider().glyphs(style.getFont());
		BakedGlyph alt = src.getRandomGlyph(QAT_RNG, Mth.ceil(info.getAdvance(false)));
		return alt == null ? glyph : alt;
	}

	/**
	 * 밑줄 · 취소선 하나 — 그림자 축 모양을 먼저(뒤) 깔고 선을 그 위에.
	 * 월드에서 글자 패스가 깊이를 한 칸씩 쌓아 올리므로(QatGlyph) 축이 있을 때 선은 그보다 위 깊이에 둔다.
	 */
	@Unique
	private void qat$line(EffectGlyph fx, float x0, float x1, float ya, float yb, QatResolved r, QatShadowSpec sh,
						  int fxShadow, int color, int shadowColor, float shadowOffset) {
		float y0 = lineY(ya, r);
		float y1 = lineY(yb, r);
		float depth = 0.01f;
		if (sh != null) {
			depth = QatGlyph.lineDepth(sh, true);
			if (fxShadow != 0) {
				// 글자 축과 같은 단위 — shadowOffset 은 이 글자의 도트 1칸 × 크기
				float w = (sh.kind == QatShadowSpec.Kind.SIGN_GLOW ? 1f : sh.w) * shadowOffset;
				switch (sh.kind) {
					case HORIZONTAL -> addEffect(fx.createEffect(x0 + w, y0, x1 + w, y1, 0f, fxShadow, 0, 0f));
					case VERTICAL -> addEffect(fx.createEffect(x0, y0 + w, x1, y1 + w, 0f, fxShadow, 0, 0f));
					// 8방향 테두리를 겹친 것과 같은 꼴 — 사방으로 w 만큼 키운 사각형 하나
					case OUTLINE, SIGN_GLOW -> addEffect(fx.createEffect(x0 - w, y0 - w, x1 + w, y1 + w, 0f, fxShadow, 0, 0f));
					default -> {
					}
				}
			}
		}
		addEffect(fx.createEffect(x0, y0, x1, y1, depth, color, shadowColor, shadowOffset));
	}

	/** 그림자 축의 색 — c → 바닐라 shadow_color 칸 → 본문 ¼(설계 3-5) · 알파 배율을 곱한다 */
	@Unique
	private int qat$shadowAxisColor(QatShadowSpec sh, Style style, int color) {
		if (sh.kind == QatShadowSpec.Kind.NONE) {
			return 0;
		}
		int base;
		if (sh.hasColor) {
			base = qat$mulAlpha(sh.color, ((color >>> 24) & 0xFF) / 255f);
		} else if (style.getShadowColor() != null) {
			base = getShadowColor(style, color);
		} else {
			base = (color & 0xFF000000) | ((((color >> 16) & 0xFF) / 4) << 16) | ((((color >> 8) & 0xFF) / 4) << 8) | ((color & 0xFF) / 4);
		}
		return qat$mulAlpha(base, sh.alpha);
	}

	@Unique
	private static int qat$mulAlpha(int argb, float k) {
		int a = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 0xFF) * k)));
		return (a << 24) | (argb & 0xFFFFFF);
	}

	@Unique
	private float lineY(float v, QatResolved r) {
		float ay = this.y + QatGlyph.BASELINE;
		return ay + (v - ay) * r.scale + r.offset;
	}
}
