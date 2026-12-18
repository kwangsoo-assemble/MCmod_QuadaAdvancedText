package kr.asmbl.qat.fabric;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** QatOutline.dotSize — 아틀라스 크기가 달라도 같은 글자는 같은 도트 */
class DotSizeTest {

	/** 갈무리 한글 칸 — 18텍셀 · 화면 높이 12 → 도트 ⅔ */
	private static float galmuri(float atlas) {
		float v0 = 40f / atlas;
		return QatOutline.dotSize(v0, v0 + 18f / atlas, -1f, 11f, atlas);
	}

	@Test
	void sameDotOnEveryAtlasSize() {
		for (float atlas : new float[] {256f, 1024f, 2048f}) {
			assertEquals(2f / 3f, galmuri(atlas), 1e-4f, "atlas " + atlas);
		}
	}

	@Test
	void wrongAtlasGivesBigDot() {
		// 1024 아틀라스 글자를 256 으로 세면 도트가 1 보다 커진다 — 고치기 전 증상
		float v0 = 40f / 1024f;
		float dot = QatOutline.dotSize(v0, v0 + 18f / 1024f, -1f, 11f, 256f);
		assertEquals(true, dot > 1f, "dot " + dot);
	}

	@Test
	void unreadableGlyphIsZero() {
		assertEquals(0f, QatOutline.dotSize(0.5f, 0.5f, -1f, 11f, 1024f));
	}
}
