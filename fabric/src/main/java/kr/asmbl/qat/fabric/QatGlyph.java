package kr.asmbl.qat.fabric;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import kr.asmbl.qat.common.QatTransform;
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
 * 띠 그리기(글리치 · 리퀴드 · 노이즈)는 T6 에서 정점을 직접 낸다.
 */
public final class QatGlyph implements TextRenderable.Styled {

	/** 바닐라 글꼴의 기준선(글자 칸 위끝에서 도트) — 큰 글자는 여기에 맞춰 위로 자란다(plan 9절 A) */
	public static final float BASELINE = 7f;
	/** 효과의 크기 · 회전 축 기본 높이(글자 칸 위끝에서 도트) */
	public static final float PIVOT_Y = 4f;

	/** 렌더 스레드에서만 쓴다 — 글자마다 새로 만들지 않는다 */
	private static final QatTransform TR = new QatTransform();
	private static final Matrix4f SHEAR = new Matrix4f();

	private final TextRenderable.Styled inner;
	private final QatResolved r;
	private final int index;
	private final int cp;
	private final float x0;
	private final float y0;
	// 색을 바꿔 다시 만들 때 쓰는 원래 인자
	private final BakedGlyph glyph;
	private final int color;
	private final int shadowColor;
	private final float boldOffset;
	private final float shadowOffset;

	public QatGlyph(TextRenderable.Styled inner, QatResolved r, int index, int cp, float x0, float y0,
					BakedGlyph glyph, int color, int shadowColor, float boldOffset, float shadowOffset) {
		this.inner = inner;
		this.r = r;
		this.index = index;
		this.cp = cp;
		this.x0 = x0;
		this.y0 = y0;
		this.glyph = glyph;
		this.color = color;
		this.shadowColor = shadowColor;
		this.boldOffset = boldOffset;
		this.shadowOffset = shadowOffset;
	}

	@Override
	public void render(Matrix4fc pose, VertexConsumer consumer, int light, boolean flat) {
		QatTransform tr = TR;
		r.apply(QatClock.seconds(), index, x0, cp, tr);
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
