package kr.asmbl.qat.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DyeTest {

	private static QatDye dye(String spec) {
		return QatDye.of(QatSpecCodec.parse("qat:dye=" + spec).dye);
	}

	@Test
	void unknownName() {
		assertNull(dye("sparkle"));
	}

	@Test
	void rainbowLike1218() {
		QatDye d = dye("rainbow");
		// 1.21.8 hsvToRgb(색상 0 · 채도 0.7 · 명도 1)
		assertEquals(0xFF4D4D, d.rgb(0, 0, 0, 0, 0, 0xFFFFFF));
		// 기본 한 바퀴 3초
		assertEquals(d.rgb(0, 10, 4, 0, 0, 0), d.rgb(3, 10, 4, 0, 0, 0));
		assertNotEquals(d.rgb(0, 10, 4, 0, 0, 0), d.rgb(1, 10, 4, 0, 0, 0));
	}

	@Test
	void gradientPingPong() {
		QatDye d = dye("gradient colors=#FF0000,#0000FF len=12");
		assertEquals(0xFF0000, d.rgb(0, 0, 0, 0, 0, 0));
		assertEquals(0x0000FF, d.rgb(0, 36, 0, 0, 0, 0));
		assertEquals(0xFF0000, d.rgb(0, 72, 0, 0, 0, 0));
		// 세로 — 글자 칸 위 c1 · 아래 cN
		QatDye v = dye("gradient colors=#FF0000,#0000FF angle=90");
		assertEquals(0xFF0000, v.rgb(0, 0, 0, 0f, 0, 0));
		assertEquals(0x0000FF, v.rgb(0, 0, 0, 1f, 0, 0));
		// 색 하나면 본문 색에서 그 색으로
		assertEquals(0x123456, dye("gradient colors=#FFFFFF").rgb(0, 0, 0, 0, 0, 0xFF123456));
	}

	@Test
	void metalRows() {
		QatDye d = dye("metal");
		assertEquals(0xFFD850, d.rgb(0, 0, 0, 0, 0, 0));
		assertEquals(0xFFD850, d.rgb(0, 0, 0, 0, 1, 0));
		assertEquals(0xFFF9B2, d.rgb(0, 0, 0, 0, 2, 0));
		assertEquals(0xFFAA66, d.rgb(0, 0, 0, 0, 5, 0));
		assertEquals(0x8FB3BB, dye("metal preset=silver").rgb(0, 0, 0, 0, 7, 0));
		QatDye c = dye("metal light=#646464");
		assertEquals(0xA4A4A4, c.rgb(0, 0, 0, 0, 2, 0));
		assertEquals(0x464646, c.rgb(0, 0, 0, 0, 3, 0));
	}

	@Test
	void pulseOverTime() {
		QatDye d = dye("pulse colors=#000000,#FFFFFF f=0.5");
		assertTrue(d.uniform());
		assertEquals(0x000000, d.rgb(0, 99, 9, 0, 0, 0));
		assertEquals(0xFFFFFF, d.rgb(1, 0, 0, 0, 0, 0));
	}
}
