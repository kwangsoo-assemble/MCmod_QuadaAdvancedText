package kr.asmbl.qat.fabric;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import kr.asmbl.qat.common.QatBands;
import kr.asmbl.qat.common.QatDye;
import kr.asmbl.qat.common.QatExpr;
import kr.asmbl.qat.common.QatShadowSpec;
import kr.asmbl.qat.common.QatTransform;
import kr.asmbl.qat.fabric.mixin.BakedSheetGlyphAccessor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * 효과 글자 하나 — 바닐라 글리프를 감싸 그릴 때마다(매 프레임) 그 시각의 변형을 건다.
 * 렌더 타입 · 텍스처 · GUI 파이프라인은 바닐라 글리프 것을 그대로 쓴다(Iris 경로가 바닐라와 같다).
 * <p>
 * 자리 · 회전 · 크기 · 기울임은 변형된 포즈로 · 알파 · 밝기는 그 프레임 색으로 글리프를 새로 만들어(공개 createGlyph) 그린다.
 * 띠 효과(글리치 · 크로매틱 · 리퀴드 · 노이즈)나 그림자 축(수평 · 수직 · 테두리 · 후광)이 있으면 바닐라 renderChar 의 사각형을
 * 직접 낸다 — 차례는 후광 → 그림자 축 → 잔상(빨강 · 청록) → 본문. 시트 글리프가 아니면(글 속 그림 등) 띠 없이 글리프를 패스마다 다시 만든다.
 * <p>
 * 월드 글은 패스마다 깊이를 Z_STEP 씩 올린다 — 같은 깊이에 겹친 패스는 화소마다 번갈아 이겨(z 충돌) 잔상 · 반투명 겹이 얼룩진다.
 */
public final class QatGlyph implements TextRenderable.Styled {

	/** 바닐라 글꼴의 기준선(글자 칸 위끝에서 도트) — 큰 글자는 여기에 맞춰 위로 자란다(plan 9절 A) */
	public static final float BASELINE = 7f;
	/** 효과의 크기 · 회전 축 기본 높이(글자 칸 위끝에서 도트) */
	public static final float PIVOT_Y = 4f;
	/** 월드 글 패스 사이 깊이(글 단위) — 텍스트 디스플레이 기본 크기에서 0.1mm · 6 ~ 10블록 거리까지 갈린다 */
	public static final float Z_STEP = 0.004f;
	// 후광 깊이 칸 — 같은 글의 후광끼리 같은 깊이면 깊이 다툼으로 줄무늬가 난다 · 뒤에 넣은 후광일수록 한 칸 앞(먼저 그린 이웃 후광 위에 섞인다)
	private static final int GLOW_SLOTS = 32;
	private static final float GLOW_STEP = 0.002f;
	private static final float GLOW_BACK = -0.01f - Z_STEP - GLOW_SLOTS * GLOW_STEP;

	/** 렌더 스레드에서만 쓴다 — 글자마다 새로 만들지 않는다 */
	private static final QatTransform TR = new QatTransform();
	private static final Matrix4f SHEAR = new Matrix4f();
	private static final Matrix4f PASS = new Matrix4f();
	private static final QatBands BANDS = new QatBands();
	private static final float[] WARP = new float[2];
	/** 본문 사각형을 넓히는 도트 — 1%라 보통 크기에서는 화소 아래 · 줌으로 키워도 1화소 안팎 */
	private static final float SEAM = 0.01f;
	/** 그림자 · 테두리 사본을 넓히는 도트 — 본문 · 같은 색 사본 뒤에 깔려 겹친 만큼은 안 보인다 */
	private static final float SHADE_SEAM = 0.05f;
	/** 금속 염색 줄 수 — 1.21.8 바닐라 글자(8텍셀)의 텍셀 줄 */
	private static final int METAL_ROWS = 8;
	// 염색 — renderPasses 동안만 쓴다(렌더 스레드) · DYE 가 null 이면 꼭짓점 색 그대로
	private static QatDye DYE;
	private static double DYE_T;
	private static float DYE_PX;
	private static float DYE_Y0;
	private static float DYE_BRIGHT;
	private static int DYE_BASE;
	/** 그림자 패스도 염색 ¼ 을 따른다(그림자 색을 따로 안 준 글) */
	private static boolean DYE_SHADE;
	/** 1.21.8 크로매틱 잔상 색 — 빨강 (1, 0.25, 0) · 청록 (0, 0.75, 1) · 알파 배율 */
	private static final float CHROMA_ALPHA = 0.75f;
	private static final int MAX_COLS = QatBands.MAX_COLS;
	/** 노이즈 격자 한 칸(도트) */
	private static final float NOISE_CELL = 0.5f;
	private static final float ATLAS = 256f;
	/**
	 * 테두리 8방향 — 대각도 (±1, ±1) 그대로(바닐라 빛나는 표지판과 같다).
	 * 대각을 거리 1 로 줄이면 모서리가 깎여 부드러운 외곽선이 되어 마인크래프트 도트 느낌이 사라진다.
	 */
	private static final float[][] SQUARE8 = {
		{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
	// 사각 패스 종류
	private static final int BODY = 0;
	private static final int SHADE = 1;
	private static final int CHROMA = 2;

	private final TextRenderable.Styled inner;
	private final QatResolved r;
	private final int index;
	private final int cp;
	private final float x0;
	private final float y0;
	/** 효과 식의 x(줄 안 자리) — 테두리 벌의 밀림을 뺀 값 */
	private final float px;
	// 색을 바꿔 다시 만들 때 쓰는 원래 인자
	private final BakedGlyph glyph;
	private final int color;
	private final int shadowColor;
	private final float boldOffset;
	private final float shadowOffset;
	/** 그림자 축 색(ARGB · 0 = 없음) */
	private final int fxShadow;
	/** 빛나는 표지판 테두리 8벌 중 하나 — 본문만 그린다 */
	private final boolean outlinePass;

	public QatGlyph(TextRenderable.Styled inner, QatResolved r, int index, int cp, float x0, float y0, float px,
					BakedGlyph glyph, int color, int shadowColor, float boldOffset, float shadowOffset,
					int fxShadow, boolean outlinePass) {
		this.inner = inner;
		this.r = r;
		this.index = index;
		this.cp = cp;
		this.x0 = x0;
		this.y0 = y0;
		this.px = px;
		this.glyph = glyph;
		this.color = color;
		this.shadowColor = shadowColor;
		this.boldOffset = boldOffset;
		this.shadowOffset = shadowOffset;
		this.fxShadow = fxShadow;
		this.outlinePass = outlinePass;
	}

	/** 그림자 축이 있는 글의 밑줄 · 취소선 깊이 — 글자 패스를 다 쌓은 위(QatGlyph 와 같은 셈) */
	public static float lineDepth(QatShadowSpec sh, boolean bold) {
		return (shadePasses(sh, bold) + 4) * Z_STEP;
	}

	/** 그림자 사본이 쓰는 깊이 칸 — 축 모양 · 굵게 사본은 모두 한 칸에 그린다 */
	private static int shadePasses(QatShadowSpec sh, boolean bold) {
		return sh == null ? 1 : switch (sh.kind) {
			case HORIZONTAL, VERTICAL, OUTLINE, SIGN_GLOW -> 1;
			default -> 0;
		};
	}

	@Override
	public void render(Matrix4fc pose, VertexConsumer consumer, int light, boolean flat) {
		if (!QatPerf.active) {
			draw(pose, consumer, light, flat);
			return;
		}
		long t0 = QatPerf.start();
		draw(pose, consumer, light, flat);
		QatPerf.draw(t0);
	}

	private void draw(Matrix4fc pose, VertexConsumer consumer, int light, boolean flat) {
		QatTransform tr = TR;
		double t = QatClock.seconds();
		r.apply(t, index, px, cp, tr);
		BakedSheetGlyphAccessor sheet = glyph instanceof BakedSheetGlyph ? (BakedSheetGlyphAccessor) (Object) glyph : null;
		QatShadowSpec sh = outlinePass ? null : r.shadow;
		// 빛나는 표지판 테두리 벌은 테두리 색 그대로 — 염색은 본문만
		QatDye dye = outlinePass ? null : r.dye;
		QatBands bands = null;
		if (r.codes.length > 0 || sh != null || dye != null) {
			bands = BANDS;
			// 띠 효과가 있으면 글자 높이 1도트에 띠 하나(바닐라 8줄) · 그 밖은 통째 한 장
			// 금속 염색은 글자 칸을 8줄로 — 바닐라 8텍셀 글자는 1.21.8 텍셀 줄과 같고, 16텍셀 한글 · 갈무리는 칸 높이에 비례해 줄이 두꺼워진다
			int rows = 1;
			if (sheet != null && dye != null && dye.perRow()) {
				rows = Math.max(METAL_ROWS, r.codes.length > 0 ? Math.round(sheet.qat$down() - sheet.qat$up()) : 0);
			} else if (sheet != null && r.codes.length > 0) {
				rows = Math.round(sheet.qat$down() - sheet.qat$up());
			}
			bands.reset(rows);
			if (r.codes.length > 0) {
				r.applyBands(t, index, px, tr, bands);
			}
		}
		if (tr.alpha < 0.004f) {
			return;
		}
		Matrix4f m = poseFor(pose, tr);
		if (bands != null && (bands.active || sh != null || dye != null)) {
			renderPasses(sheet, bands, sh, dye, tr, t, m, consumer, light, flat);
			return;
		}
		if (tr.alpha == 1f && tr.bright == 1f) {
			inner.render(m, consumer, light, flat);
			return;
		}
		// 그 프레임 색으로 바닐라 글리프를 새로 만든다 — 그림자 색도 같은 비율(본문 ¼ 규칙이 유지된다)
		TextRenderable.Styled g = glyph.createGlyph(x0, y0, tint(color, tr.alpha, tr.bright),
			shadowColor == 0 ? 0 : tint(shadowColor, tr.alpha, tr.bright), inner.style(), boldOffset, shadowOffset);
		if (g != null) {
			g.render(m, consumer, light, flat);
		}
	}

	/** 그 프레임의 포즈 — 위아래 자리 · 크기(기준선 축) · 효과 변형 */
	private Matrix4f poseFor(Matrix4fc pose, QatTransform tr) {
		// 포즈를 왼쪽에 둔다 — 새 행렬에 쓴다(research 13절 함정 2)
		Matrix4f m = new Matrix4f(pose);
		if (r.offset != 0) {
			m.translate(0, r.offset, 0);
		}
		float s = r.scale;
		if (s != 1f) {
			float ay = y0 + BASELINE;
			m.translate(x0, ay, 0).scale(s, s, 1).translate(-x0, -ay, 0);
		}
		if (!tr.isIdentity()) {
			float cx = (inner.left() + inner.right()) * 0.5f;
			float cy = y0 + (Float.isNaN(tr.pivotY) ? PIVOT_Y : tr.pivotY);
			m.translate(tr.dx + cx, tr.dy + cy, 0);
			if (tr.rot != 0) {
				m.rotateZ((float) Math.toRadians(tr.rot));
			}
			if (tr.sx != 1f || tr.sy != 1f) {
				m.scale(tr.sx, tr.sy, 1);
			}
			if (tr.shear != 0) {
				// 글자 위끝이 shear 도트만큼 밀린다 — 축 높이에서는 그대로
				float k = tr.shear / Math.max(1f, cy - y0);
				m.mul(SHEAR.identity().m10(-k));
			}
			m.translate(-cx, -cy, 0);
		}
		return m;
	}

	/** 바닐라 renderChar 차례를 패스로 — 그림자(축) → 잔상 둘 → 본문(+굵게) */
	private void renderPasses(BakedSheetGlyphAccessor g, QatBands b, QatShadowSpec sh, QatDye dye, QatTransform tr, double t,
							  Matrix4f m, VertexConsumer c, int light, boolean flat) {
		Style st = inner.style();
		boolean italic = st.isItalic();
		boolean bold = st.isBold();
		float zs = flat ? 0f : Z_STEP;
		int layer = 0;
		// 염색 — 시트 글리프는 꼭짓점마다(quads) · 아니면 글자 가운데 한 색 · 그림자를 따로 안 준 글은 그림자도 염색 ¼
		int base = color;
		int shadeBase = shadowColor;
		int fxBase = fxShadow;
		boolean follow = dye != null && st.getShadowColor() == null && (sh == null || !sh.hasColor);
		if (dye != null && g == null) {
			int rgb = dye.rgb(t, px + 3f, y0 + 4f, 0.5f, 3, color);
			base = (color & 0xFF000000) | rgb;
			if (follow) {
				shadeBase = quarter(shadowColor, rgb);
				fxBase = quarter(fxShadow, rgb);
			}
			dye = null;
		}
		DYE = dye;
		if (dye != null) {
			DYE_T = t;
			DYE_PX = px;
			DYE_Y0 = y0;
			DYE_BRIGHT = tr.bright;
			DYE_BASE = color;
			DYE_SHADE = follow;
		}
		Pass p = new Pass(g, b, m, c, light, italic);

		// 1. 후광은 따로 구운 그림 한 장으로 — glowGlyph() 가 본문보다 먼저 그린다
		// 2. 그림자 — 바닐라 대각 · 축 모양
		if (sh == null) {
			if (shadeBase != 0) {
				int sc = tint(shadeBase, tr.alpha, tr.bright);
				p.draw(x0 + shadowOffset, y0 + shadowOffset, layer * zs, sc, bold, 0f, 0f, SHADE);
				if (bold) {
					p.draw(x0 + boldOffset + shadowOffset, y0 + shadowOffset, layer * zs, sc, true, 0f, 0f, SHADE);
				}
				layer++;
			}
		} else if (fxBase != 0 && sh.kind != QatShadowSpec.Kind.GLOW) {
			int sc = tint(fxBase, tr.alpha, tr.bright);
			// 축의 너비 w 는 그 글자의 도트 칸 수 — 단위는 accept 가 셈한 그림자 거리(그 글자 도트 1칸 · 바닐라 8텍셀 글자는 1)
			float w = (sh.kind == QatShadowSpec.Kind.SIGN_GLOW ? 1f : sh.w) * shadowOffset;
			// 같은 색 사본은 모두 한 깊이 — 사본마다 Z_STEP 씩 띄우면 원근 탓에 화면 가장자리로 갈수록 사본끼리 어긋나
			// 가까이(줌) 볼 때 텍셀 경계에 1화소 틈이 났다. 같은 색이라 같은 깊이에서 겹쳐도 얼룩이 없다
			switch (sh.kind) {
				case HORIZONTAL -> shade(p, w, 0f, layer, zs, sc, bold);
				case VERTICAL -> shade(p, 0f, w, layer, zs, sc, bold);
				case OUTLINE, SIGN_GLOW -> {
					for (float[] dir : SQUARE8) {
						shade(p, dir[0] * w, dir[1] * w, layer, zs, sc, bold);
					}
				}
				default -> {
				}
			}
			layer++;
		}
		// 3. 잔상
		if (b.chroma > 0f && g != null) {
			int a = Math.round(((color >>> 24) & 0xFF) * tr.alpha * CHROMA_ALPHA);
			int red = b.chromaTint ? mulRgb(color, 1f, 0.25f, 0f) : 0xFF4000;
			int cyan = b.chromaTint ? mulRgb(color, 0f, 0.75f, 1f) : 0x00BFFF;
			p.draw(x0, y0, layer++ * zs, (a << 24) | (red & 0xFFFFFF), bold, -b.chroma + b.chromaJx, b.chromaJy, CHROMA);
			p.draw(x0, y0, layer++ * zs, (a << 24) | (cyan & 0xFFFFFF), bold, b.chroma - b.chromaJx, -b.chromaJy, CHROMA);
		}
		// 4. 본문
		int body = tint(base, tr.alpha, tr.bright);
		p.draw(x0, y0, layer * zs, body, bold, 0f, 0f, BODY);
		if (bold) {
			p.draw(x0 + boldOffset, y0, layer * zs, body, true, 0f, 0f, BODY);
		}
		DYE = null;
	}

	private void shade(Pass p, float dx, float dy, int layer, float zs, int sc, boolean bold) {
		p.draw(x0 + dx, y0 + dy, layer * zs, sc, bold, 0f, 0f, SHADE);
		if (bold) {
			p.draw(x0 + boldOffset + dx, y0 + dy, layer * zs, sc, true, 0f, 0f, SHADE);
		}
	}

	/** 후광 세기 — 맥동은 초당 pulse 번 0.4 ~ 1 · 깜박임은 50ms 걸음마다 flicker 확률로 0.35배 */
	private float glowPulse(QatShadowSpec sh, double t) {
		float k = 1f;
		if (sh.pulse > 0f) {
			k *= 0.7f + 0.3f * (float) Math.sin(t * sh.pulse * Math.PI * 2);
		}
		if (sh.flicker > 0f && QatExpr.hash(Math.floor(t * 20), index * 7.31) < sh.flicker) {
			k *= 0.35f;
		}
		return k;
	}

	/** 이 글자의 후광 — 글리프 목록의 본문들 앞에 넣는다(먼저 그려져 이웃 글자 본문을 덮지 않는다) */
	public TextRenderable.Styled glowGlyph(QatGlowAtlas.Entry entry, int slot) {
		return new Glow(entry, slot);
	}

	/** 구운 후광 그림 한 장 — 글자와 같은 변형(자리 · 회전 · 크기)을 받는다 */
	private void renderGlow(QatGlowAtlas.Entry e, int slot, Matrix4fc pose, VertexConsumer c, int light, boolean flat) {
		QatShadowSpec sh = r.shadow;
		if (sh == null || fxShadow == 0 || !(glyph instanceof BakedSheetGlyph)) {
			return;
		}
		BakedSheetGlyphAccessor g = (BakedSheetGlyphAccessor) (Object) glyph;
		QatTransform tr = TR;
		double t = QatClock.seconds();
		r.apply(t, index, px, cp, tr);
		if (r.codes.length > 0) {
			// 글자 통째 변형(글리치 튐 · 블링크)은 후광도 같이 받는다
			BANDS.reset(1);
			r.applyBands(t, index, px, tr, BANDS);
		}
		int src = fxShadow;
		if (r.dye != null && !sh.hasColor && inner.style().getShadowColor() == null) {
			src = quarter(fxShadow, r.dye.rgb(t, px + 3f, y0 + 4f, 0.5f, 3, color));
		}
		int col = tint(src, tr.alpha * glowPulse(sh, t), tr.bright);
		if (((col >>> 24) & 0xFF) == 0) {
			return;
		}
		Matrix4f m = poseFor(pose, tr);
		Style st = inner.style();
		// 굵게는 본문 둘(x · x + boldOffset)의 가운데에 한 장
		float bx = x0 + g.qat$left() + (st.isBold() ? boldOffset * 0.5f : 0f);
		float by = y0 + g.qat$up();
		float ra = g.qat$up() + e.y0;
		float rb = g.qat$up() + e.y1;
		float sa = st.isItalic() ? 1f - 0.25f * ra : 0f;
		float sb = st.isItalic() ? 1f - 0.25f * rb : 0f;
		// 배경(−0.01) 뒤 — 배경은 글보다 나중에 그려져서, 앞에 두면 후광이 깊이를 써서 배경을 지운다 · 뒤에 두면 배경이 후광 위에 섞인다
		float z = flat ? 0f : GLOW_BACK + (slot % GLOW_SLOTS) * GLOW_STEP;
		c.addVertex(m, bx + e.x0 + sa, by + e.y0, z).setColor(col).setUv(e.u0, e.v0).setLight(light);
		c.addVertex(m, bx + e.x0 + sb, by + e.y1, z).setColor(col).setUv(e.u0, e.v1).setLight(light);
		c.addVertex(m, bx + e.x1 + sb, by + e.y1, z).setColor(col).setUv(e.u1, e.v1).setLight(light);
		c.addVertex(m, bx + e.x1 + sa, by + e.y0, z).setColor(col).setUv(e.u1, e.v0).setLight(light);
	}

	private final class Glow implements TextRenderable.Styled {
		private final QatGlowAtlas.Entry entry;
		private final int slot;

		Glow(QatGlowAtlas.Entry entry, int slot) {
			this.entry = entry;
			this.slot = slot;
		}

		@Override
		public void render(Matrix4fc pose, VertexConsumer consumer, int light, boolean flat) {
			long t0 = QatPerf.start();
			if (entry.ready) {
				renderGlow(entry, slot, pose, consumer, light, flat);
			} else {
				QatGlowAtlas.advance(entry);
			}
			QatPerf.glowDraw(t0);
		}

		// 아직 안 구워졌으면 본문 것을 빌려 준다(아무것도 안 그린다)

		@Override
		public RenderType renderType(Font.DisplayMode mode) {
			if (!entry.ready) {
				return inner.renderType(mode);
			}
			// 빛나는 표지판은 바깥선 8벌을 NORMAL 로 · 본문을 POLYGON_OFFSET(앞으로 밀기)으로 그린다
			// 후광까지 밀면 비스듬히 볼수록 밀기가 커져 바깥선 앞으로 넘어온다 — 후광은 밀지 않는다(깊이로만 뒤)
			return entry.renderTypes.select(mode == Font.DisplayMode.POLYGON_OFFSET ? Font.DisplayMode.NORMAL : mode);
		}

		@Override
		public GpuTextureView textureView() {
			return entry.ready ? entry.view : inner.textureView();
		}

		@Override
		public GuiPipeline guiPipeline() {
			return entry.ready ? entry.renderTypes.guiPipeline() : inner.guiPipeline();
		}

		@Override
		public float left() {
			return QatGlyph.this.left();
		}

		@Override
		public float top() {
			return QatGlyph.this.top();
		}

		@Override
		public float right() {
			return QatGlyph.this.right();
		}

		@Override
		public float bottom() {
			return QatGlyph.this.bottom();
		}

		@Override
		public Style style() {
			return inner.style();
		}

		// 눌리는 자리는 본문이 맡는다 — 후광은 빈 자리

		@Override
		public float activeLeft() {
			return x0;
		}

		@Override
		public float activeTop() {
			return y0;
		}

		@Override
		public float activeRight() {
			return x0;
		}

		@Override
		public float activeBottom() {
			return y0;
		}
	}

	/** 한 패스 그리기 — 시트 글리프면 사각을 직접 · 아니면 글리프를 그 색으로 새로 만들어 밀어 그린다 */
	private final class Pass {
		final BakedSheetGlyphAccessor g;
		final QatBands b;
		final Matrix4f m;
		final VertexConsumer c;
		final int light;
		final boolean italic;

		Pass(BakedSheetGlyphAccessor g, QatBands b, Matrix4f m, VertexConsumer c, int light, boolean italic) {
			this.g = g;
			this.b = b;
			this.m = m;
			this.c = c;
			this.light = light;
			this.italic = italic;
		}

		void draw(float x, float y, float z, int argb, boolean bold, float passDx, float passDy, int mode) {
			if (((argb >>> 24) & 0xFF) == 0) {
				return;
			}
			if (g != null) {
				quads(g, b, m, c, light, x, y, z, argb, italic, bold, passDx, passDy, mode);
				return;
			}
			if (mode == CHROMA) {
				return;
			}
			// 시트 글리프가 아니다 — 글리프를 그 색 · 그림자 없이 새로 만들어 자리만 민다(굵게 겹침은 글리프가 한다)
			TextRenderable.Styled one = glyph.createGlyph(x0, y0, argb, 0, inner.style(), boldOffset, shadowOffset);
			if (one != null) {
				one.render(PASS.set(m).translate(x - x0, y - y0, z), c, light, true);
			}
		}
	}

	/**
	 * 글자 사각형을 b.rows 개의 가로 띠로 — 바닐라 render(…) 의 꼭짓점 넷(이탤릭 shearTop/Bottom · 굵게 extraThickness)을 띠마다 낸다.
	 * 리퀴드 비틀기가 있으면 띠를 다시 1도트 칸으로 나눠 꼭짓점을 1.21.8 식으로 옮긴다(이웃 칸과 꼭짓점이 같아 매끈하게 휜다).
	 * CHROMA 면 b.chromaRow 가 0 인 띠는 건너뛰고 밀림에 그 띠의 세기를 곱한다 · BODY 만 띠 밝기를 받는다.
	 */
	private static void quads(BakedSheetGlyphAccessor g, QatBands b, Matrix4f m, VertexConsumer c, int light,
							  float x, float y, float z, int argb, boolean italic, boolean bold,
							  float passDx, float passDy, int mode) {
		float up = g.qat$up();
		float down = g.qat$down();
		float left = g.qat$left();
		float right = g.qat$right();
		float u0 = g.qat$u0();
		float u1 = g.qat$u1();
		float v0 = g.qat$v0();
		float v1 = g.qat$v1();
		// 사각형 바깥 모서리만 넓힌다(UV 는 그대로 · 끝 텍셀이 조금 넓어진다) — 굵게는 바닐라 extraThickness 0.1
		// 모든 패스를 조금 더: 한 사각형의 가장자리와 다른 사각형의 텍셀 경계(UV 로 갈리는 자리)가 화소 안에서
		// 조금 어긋나면 그 사이 화소 한 줄이 비어, 줌으로 보면 테두리에 1화소 틈이 보였다
		float e = (bold ? 0.1f : 0f) + (mode == SHADE ? SHADE_SEAM : SEAM);
		int n = b.rows;
		float h = (down - up) / n;
		// 노이즈 격자는 글꼴 해상도와 무관하게 반 도트 칸 — 1.21.8(16화소 글꼴 · ±½텍셀)에서 보이던 굵기 그대로.
		// 8화소 글꼴에 텍셀(1도트) 칸 · ±½도트를 쓰면 1도트 획이 조각나 글자를 못 읽는다
		int sub = 1;
		int cols = 1;
		if (b.grid) {
			sub = Math.max(1, Math.min(4, Math.round(h / NOISE_CELL)));
			cols = Math.max(1, Math.min(MAX_COLS, Math.round((right - left) / NOISE_CELL)));
		}
		if (b.warp) {
			// 비틀기는 1도트 칸마다
			cols = Math.max(cols, Math.min(MAX_COLS, Math.round(right - left)));
		}
		// 비틀기는 텍셀 단위(1.21.8 q.texel) — 그 글자의 텍셀 1칸 화면 크기를 곱한다
		float texel = 0f;
		if (b.warp) {
			texel = QatOutline.dotSize(g);
			if (texel <= 0f) {
				texel = 1f;
			}
		}
		float cw = (right - left) / cols;
		for (int k = 0; k < n; k++) {
			float pd = passDx;
			float pdy = passDy;
			if (mode == CHROMA) {
				if (b.chromaRow[k] <= 0f) {
					continue;
				}
				pd *= b.chromaRow[k];
				pdy *= b.chromaRow[k];
			}
			int col = tint(argb, b.alpha[k], mode == BODY ? b.bright[k] : 1f);
			if (((col >>> 24) & 0xFF) == 0) {
				continue;
			}
			boolean dy = DYE != null && (mode == BODY || (mode == SHADE && DYE_SHADE));
			float br = DYE_BRIGHT * (mode == BODY ? b.bright[k] : 1f);
			for (int si = 0; si < sub; si++) {
				float ra = up + (k + (float) si / sub) * h;
				float rb = up + (k + (float) (si + 1) / sub) * h;
				float ya = y + ra + pdy - (k == 0 && si == 0 ? e : 0f);
				float yb = y + rb + pdy + (k == n - 1 && si == sub - 1 ? e : 0f);
				float va = v0 + (v1 - v0) * (k * sub + si) / (n * sub);
				float vb = v0 + (v1 - v0) * (k * sub + si + 1) / (n * sub);
				float sa = italic ? 1f - 0.25f * ra : 0f;
				float sb = italic ? 1f - 0.25f * rb : 0f;
				int row = dy ? (int) Math.floor(((ra + rb) * 0.5f - up) / (down - up) * METAL_ROWS) : 0;
				float yna = (ra - up) / (down - up);
				float ynb = (rb - up) / (down - up);
				float bx = x + b.dx[k] + pd + (b.grid ? b.nx[(k * sub + si) % QatBands.MAX_ROWS] * NOISE_CELL : 0f);
				for (int ci = 0; ci < cols; ci++) {
					float la = left + ci * cw;
					float lb = la + cw;
					float ua = u0 + (u1 - u0) * ci / cols;
					float ub = u0 + (u1 - u0) * (ci + 1) / cols;
					float ea = ci == 0 ? -e : 0f;
					float eb = ci == cols - 1 ? e : 0f;
					// 칸 세로 밀림은 같은 칸의 모든 줄에 같게 — 줄 사이가 세로로 벌어지지 않는다
					float cy = b.grid ? b.ny[ci % MAX_COLS] * NOISE_CELL : 0f;
					vertex(m, c, b, texel, bx + la + sa + ea, ya + cy, z, ua, va, dy ? dc(col, la, ra, yna, row, mode, br) : col, light);
					vertex(m, c, b, texel, bx + la + sb + ea, yb + cy, z, ua, vb, dy ? dc(col, la, rb, ynb, row, mode, br) : col, light);
					vertex(m, c, b, texel, bx + lb + sb + eb, yb + cy, z, ub, vb, dy ? dc(col, lb, rb, ynb, row, mode, br) : col, light);
					vertex(m, c, b, texel, bx + lb + sa + eb, ya + cy, z, ub, va, dy ? dc(col, lb, ra, yna, row, mode, br) : col, light);
				}
			}
		}
	}

	private static void vertex(Matrix4f m, VertexConsumer c, QatBands b, float texel,
							   float x, float y, float z, float u, float v, int col, int light) {
		if (b.warp) {
			warp(b, u, v);
			x += WARP[0] * texel;
			y += WARP[1] * texel;
		}
		c.addVertex(m, x, y, z).setColor(col).setUv(u, v).setLight(light);
	}

	/**
	 * 1.21.8 apply_liquid — 조각 셰이더는 UV 를 d 만큼 밀어 읽었다(그림이 −d 로 옮겨 보인다).
	 * 여기서는 꼭짓점을 −d 로 옮긴다 · 위상은 아틀라스 UV 그대로라 글자마다 휘는 모양이 다르다.
	 */
	private static void warp(QatBands b, float u, float v) {
		double tt = b.warpT;
		WARP[0] = (float) (-Math.sin(v * b.warpK1 + tt) * Math.cos(u * b.warpK2 - 0.7 * tt) * b.warpA);
		WARP[1] = (float) (-Math.cos(u * b.warpK1 - tt) * Math.sin(v * b.warpK2 + 0.7 * tt) * b.warpA);
	}

	/** 염색한 꼭짓점 색 — 알파는 그 띠 색에서 · 밝기는 효과 · 띠 밝기 · 그림자는 ¼ */
	private static int dc(int col, float lx, float ly, float yN, int row, int mode, float br) {
		int rgb = DYE.rgb(DYE_T, DYE_PX + lx, DYE_Y0 + ly, yN, row, DYE_BASE);
		if (mode == SHADE) {
			rgb = (rgb >> 2) & 0x3F3F3F;
		}
		return tint((col & 0xFF000000) | rgb, 1f, br);
	}

	/** 바닐라 그림자 규칙(본문 ¼)으로 rgb 를 argb 의 알파에 — argb 가 0 이면 0 */
	private static int quarter(int argb, int rgb) {
		return argb == 0 ? 0 : (argb & 0xFF000000) | ((rgb >> 2) & 0x3F3F3F);
	}

	/** RGB 에 채널별 배율(알파는 그대로) */
	static int mulRgb(int argb, float r, float g, float b) {
		int rr = Math.round(((argb >> 16) & 0xFF) * r);
		int gg = Math.round(((argb >> 8) & 0xFF) * g);
		int bb = Math.round((argb & 0xFF) * b);
		return (argb & 0xFF000000) | (rr << 16) | (gg << 8) | bb;
	}

	/** ARGB 에 알파 배율 · 밝기 배율 — 밝기는 채널마다 255 에서 자른다 */
	static int tint(int argb, float alpha, float bright) {
		int a = Math.round(((argb >>> 24) & 0xFF) * alpha);
		int rr = Math.min(255, Math.round(((argb >> 16) & 0xFF) * bright));
		int gg = Math.min(255, Math.round(((argb >> 8) & 0xFF) * bright));
		int bb = Math.min(255, Math.round((argb & 0xFF) * bright));
		return (Math.max(0, Math.min(255, a)) << 24) | (rr << 16) | (gg << 8) | bb;
	}

	private float sx(float v) {
		return x0 + (v - x0) * r.scale;
	}

	private float sy(float v) {
		float ay = y0 + BASELINE;
		return ay + (v - ay) * r.scale + r.offset;
	}

	@Override
	public RenderType renderType(Font.DisplayMode mode) {
		return inner.renderType(mode);
	}

	@Override
	public GpuTextureView textureView() {
		return inner.textureView();
	}

	@Override
	public GuiPipeline guiPipeline() {
		return inner.guiPipeline();
	}

	// 범위 — 크기 · 자리 · margin 을 넣는다(배경 · 잘림 · 클릭)

	@Override
	public float left() {
		return sx(inner.left()) - r.margin;
	}

	@Override
	public float top() {
		return sy(inner.top()) - r.margin;
	}

	@Override
	public float right() {
		return sx(inner.right()) + r.margin;
	}

	@Override
	public float bottom() {
		return sy(inner.bottom()) + r.margin;
	}

	@Override
	public Style style() {
		return inner.style();
	}

	@Override
	public float activeLeft() {
		return sx(inner.activeLeft());
	}

	@Override
	public float activeTop() {
		return sy(inner.activeTop());
	}

	@Override
	public float activeRight() {
		return sx(inner.activeRight());
	}

	@Override
	public float activeBottom() {
		return sy(inner.activeBottom());
	}
}
