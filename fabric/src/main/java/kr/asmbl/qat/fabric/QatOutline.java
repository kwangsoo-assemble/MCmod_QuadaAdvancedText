package kr.asmbl.qat.fabric;

import kr.asmbl.qat.fabric.mixin.BakedSheetGlyphAccessor;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;

/**
 * 빛나는 표지판 테두리(Font.prepare8xTextOutline) 상태 — 글을 준비하는 스레드(렌더 스레드)에서만 읽고 쓴다.
 * <p>
 * 테두리 8벌을 준비하는 동안 active · 지금 벌의 가로 밀림 offX(도트) — 효과 위상은 밀림을 뺀 자리로 계산해 8벌이 본문과 함께 움직인다.
 * 테두리 벌 안의 효과 글은 본문만 그린다(그림자 축 · 후광 · 잔상을 8번 겹쳐 그리지 않는다).
 */
public final class QatOutline {

	/** 글꼴 아틀라스 한 장의 크기(FontTexture.SIZE) */
	private static final float ATLAS = 256f;

	public static boolean active;
	public static float offX;

	private QatOutline() {
	}

	/**
	 * 테두리를 미는 거리 — 바닐라는 비트맵 글자도 늘 1.0(도트 1칸)이라 도트가 잔 글자(높이 12 한글 ≈ ⅔칸)는 사본 사이에 틈이 난다(M86).
	 * 시트 글리프면 그 글자의 도트 1칸(화면 높이 ÷ 텍셀 수)과 견줘 작은 쪽을 쓴다.
	 */
	public static float fixedOffset(float vanilla, BakedGlyph glyph) {
		if (glyph instanceof BakedSheetGlyph) {
			float dot = dotSize((BakedSheetGlyphAccessor) (Object) glyph);
			if (dot > 0f && dot < vanilla) {
				return dot;
			}
		}
		return vanilla;
	}

	/**
	 * 그림자 · 굵게 덧그림을 미는 거리 — 바닐라는 늘 1.0 이라 도트가 잔 글자(갈무리 ⅔ · 유니폰트 ½)는
	 * 그림자가 1.5 · 2 텍셀 떨어지고 굵게는 두 겹이 벌어져 보인다. 그 글자의 도트 1칸만큼만 민다 · 설정 mode=off 면 바닐라 그대로.
	 */
	public static float dotOffset(float vanilla, BakedGlyph glyph) {
		return QatConfig.mode == QatConfig.Mode.OFF ? vanilla : fixedOffset(vanilla, glyph);
	}

	/** 시트 글리프 텍셀 1칸의 화면 크기(도트) — 못 재면 0 */
	public static float dotSize(BakedSheetGlyphAccessor g) {
		float texels = Math.round((g.qat$v1() - g.qat$v0()) * ATLAS);
		return texels < 1f ? 0f : (g.qat$down() - g.qat$up()) / texels;
	}
}
