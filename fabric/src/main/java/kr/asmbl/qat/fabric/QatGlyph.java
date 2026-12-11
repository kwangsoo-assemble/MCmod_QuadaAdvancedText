package kr.asmbl.qat.fabric;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import kr.asmbl.qat.common.QatBands;
import kr.asmbl.qat.common.QatTransform;
import kr.asmbl.qat.fabric.mixin.BakedSheetGlyphAccessor;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * 효과 글자 하나 — 바닐라 글리프를 감싸 그릴 때마다(매 프레임) 그 시각의 변형을 건다.
 * 렌더 타입 · 텍스처 · GUI 파이프라인은 바닐라 글리프 것을 그대로 쓴다(Iris 경로가 바닐라와 같다).
 * <p>
 * 자리 · 회전 · 크기 · 기울임은 변형된 포즈로 · 알파 · 밝기는 그 프레임 색으로 글리프를 새로 만들어(공개 createGlyph) 그린다.
 * 띠 효과(글리치 · 크로매틱 · 리퀴드 · 노이즈)가 있으면 바닐라 renderChar 의 사각형을 가로 띠로 나눠 정점을 직접 낸다
 * — 차례는 그림자 → 잔상(빨강 · 청록) → 본문 · 시트 글리프가 아니면(글 속 그림 등) 띠 없이 포즈만 바꿔 그린다.
 */
public final class QatGlyph implements TextRenderable.Styled {

	/** 바닐라 글꼴의 기준선(글자 칸 위끝에서 도트) — 큰 글자는 여기에 맞춰 위로 자란다(plan 9절 A) */
	public static final float BASELINE = 7f;
	/** 효과의 크기 · 회전 축 기본 높이(글자 칸 위끝에서 도트) */
	public static final float PIVOT_Y = 4f;

	/** 렌더 스레드에서만 쓴다 — 글자마다 새로 만들지 않는다 */
	private static final QatTransform TR = new QatTransform();
	private static final Matrix4f SHEAR = new Matrix4f();
	private static final QatBands BANDS = new QatBands();
	/** 바닐라 renderChar 의 그림자 깊이 · 굵게 겹침 깊이 */
	private static final float SHADOW_DEPTH = 0.03f;
	private static final float Z_FIGHTER = 0.001f;
	/** 1.21.8 크로매틱 잔상 색 — 빨강 (1, 0.25, 0) · 청록 (0, 0.75, 1) · 알파 배율 */
	private static final float CHROMA_ALPHA = 0.75f;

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

	public QatGlyph(TextRenderable.Styled inner, QatResolved r, int index, int cp, float x0, float y0, float px,
					BakedGlyph glyph, int color, int shadowColor, float boldOffset, float shadowOffset) {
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
	}

	@Override
	public void render(Matrix4fc pose, VertexConsumer consumer, int light, boolean flat) {
		QatTransform tr = TR;
		double t = QatClock.seconds();
		r.apply(t, index, px, cp, tr);
		BakedSheetGlyphAccessor sheet = null;
		QatBands bands = null;
		if (r.codes.length > 0) {
			bands = BANDS;
			if (glyph instanceof BakedSheetGlyph) {
				sheet = (BakedSheetGlyphAccessor) (Object) glyph;
				// 글자 높이 1도트에 띠 하나(바닐라 8줄 · 큰 글꼴도 8도트 높이면 8줄)
				bands.reset(Math.round(sheet.qat$down() - sheet.qat$up()));
			} else {
				bands.reset(1);
			}
			r.applyBands(t, index, px, tr, bands);
		}
		if (tr.alpha < 0.004f) {
			return;
		}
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
		if (sheet != null && bands.active) {
			renderBands(sheet, bands, tr, m, consumer, light, flat);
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

	/** 바닐라 renderChar 차례를 띠로 — 그림자(+굵게) → 잔상 둘 → 본문(+굵게) */
	private void renderBands(BakedSheetGlyphAccessor g, QatBands b, QatTransform tr, Matrix4f m,
							 VertexConsumer c, int light, boolean flat) {
		Style st = inner.style();
		boolean italic = st.isItalic();
		boolean bold = st.isBold();
		float zBold = flat ? 0f : Z_FIGHTER;
		float zBody = 0f;
		if (shadowColor != 0) {
			int sc = tint(shadowColor, tr.alpha, tr.bright);
			quads(g, b, m, c, light, x0 + shadowOffset, y0 + shadowOffset, 0f, sc, italic, bold, 0f, 0f, false);
			if (bold) {
				quads(g, b, m, c, light, x0 + boldOffset + shadowOffset, y0 + shadowOffset, zBold, sc, italic, true, 0f, 0f, false);
			}
			zBody = flat ? 0f : SHADOW_DEPTH;
		}
		if (b.chroma > 0f) {
			int a = Math.round(((color >>> 24) & 0xFF) * tr.alpha * CHROMA_ALPHA);
			int red = b.chromaTint ? mulRgb(color, 1f, 0.25f, 0f) : 0xFF4000;
			int cyan = b.chromaTint ? mulRgb(color, 0f, 0.75f, 1f) : 0x00BFFF;
			float z = zBody * 0.5f;
			quads(g, b, m, c, light, x0, y0, z, (a << 24) | (red & 0xFFFFFF), italic, bold, -b.chroma + b.chromaJx, b.chromaJy, true);
			quads(g, b, m, c, light, x0, y0, z, (a << 24) | (cyan & 0xFFFFFF), italic, bold, b.chroma - b.chromaJx, -b.chromaJy, true);
		}
		int body = tint(color, tr.alpha, tr.bright);
		quads(g, b, m, c, light, x0, y0, zBody, body, italic, bold, 0f, 0f, false);
		if (bold) {
			quads(g, b, m, c, light, x0 + boldOffset, y0, zBody + zBold, body, italic, true, 0f, 0f, false);
		}
	}

	/**
	 * 글자 사각형을 b.rows 개의 가로 띠로 — 바닐라 render(…) 의 꼭짓점 넷(이탤릭 shearTop/Bottom · 굵게 extraThickness)을 띠마다 낸다.
	 * chromaPass 면 b.chromaRow 가 0 인 띠는 건너뛰고, 밀림에 그 띠의 세기를 곱한다.
	 */
	private static void quads(BakedSheetGlyphAccessor g, QatBands b, Matrix4f m, VertexConsumer c, int light,
							  float x, float y, float z, int argb, boolean italic, boolean bold,
							  float passDx, float passDy, boolean chromaPass) {
		float up = g.qat$up();
		float down = g.qat$down();
		float left = g.qat$left();
		float right = g.qat$right();
		float u0 = g.qat$u0();
		float u1 = g.qat$u1();
		float v0 = g.qat$v0();
		float v1 = g.qat$v1();
		float e = bold ? 0.1f : 0f;
		int n = b.rows;
		float h = (down - up) / n;
		for (int k = 0; k < n; k++) {
			float pd = passDx;
			float pdy = passDy;
			if (chromaPass) {
				if (b.chromaRow[k] <= 0f) {
					continue;
				}
				pd *= b.chromaRow[k];
				pdy *= b.chromaRow[k];
			}
			int col = tint(argb, b.alpha[k], chromaPass ? 1f : b.bright[k]);
			if (((col >>> 24) & 0xFF) == 0) {
				continue;
			}
			float ra = up + k * h;
			float rb = ra + h;
			float ya = y + ra + pdy - (k == 0 ? e : 0f);
			float yb = y + rb + pdy + (k == n - 1 ? e : 0f);
			float va = v0 + (v1 - v0) * k / n;
			float vb = v0 + (v1 - v0) * (k + 1) / n;
			float sa = italic ? 1f - 0.25f * ra : 0f;
			float sb = italic ? 1f - 0.25f * rb : 0f;
			float xl = x + left + b.dx[k] + pd;
			float xr = x + right + b.dx[k] + pd;
			c.addVertex(m, xl + sa - e, ya, z).setColor(col).setUv(u0, va).setLight(light);
			c.addVertex(m, xl + sb - e, yb, z).setColor(col).setUv(u0, vb).setLight(light);
			c.addVertex(m, xr + sb + e, yb, z).setColor(col).setUv(u1, vb).setLight(light);
			c.addVertex(m, xr + sa + e, ya, z).setColor(col).setUv(u1, va).setLight(light);
		}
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
