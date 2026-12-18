package kr.asmbl.qat.fabric;

import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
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

	/** 아틀라스 크기를 못 읽을 때 — 바닐라 FontTexture 한 장(256) */
	private static final float FALLBACK_ATLAS = 256f;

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
		return dotSize(g.qat$v0(), g.qat$v1(), g.qat$up(), g.qat$down(), atlasHeight(g));
	}

	/** 글자 칸 화면 높이 ÷ 텍셀 수 — 텍셀 수는 UV 높이 × 아틀라스 높이 */
	static float dotSize(float v0, float v1, float up, float down, float atlasHeight) {
		float texels = Math.round((v1 - v0) * atlasHeight);
		return texels < 1f ? 0f : (down - up) / texels;
	}

	// ⚠ 아틀라스 크기를 박지 않는다 — ImmediatelyFast 가 키운다(font_atlas_size)
	private static float atlasHeight(BakedSheetGlyphAccessor g) {
		GpuTextureView view = g.qat$textureView();
		GpuTexture tex = view == null ? null : view.texture();
		int h = tex == null ? 0 : tex.getHeight(0);
		return h > 0 ? h : FALLBACK_ATLAS;
	}
}

// ════ 설명 ════
// [아틀라스 높이] 왜: 바닐라 FontTexture 는 256 × 256 이지만 ImmediatelyFast 의 font_atlas_resizing 이
//   그 상수를 @ModifyConstant 로 font_atlas_size(이 팀 설정 1024)로 바꾼다. 256 으로 박아 두면 텍셀 수가 ¼ 로
//   세어져 도트가 1 보다 커지고, «작은 쪽을 쓴다» 에서 바닐라 1.0 으로 물러나 굵게 한글이 두 겹으로 벌어졌다
//   (2026-12-18 · 하네스 design/QAT_굵게_도트_아틀라스). 후광(QatGlowAtlas)도 같은 까닭으로 실제 크기를 읽는다.
