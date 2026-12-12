package kr.asmbl.qat.common;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RevealTest {

	/** 글자마다 앞까지 쌓인 몫 — 클라 accept 가 하는 것과 같다 */
	private static float[] units(String text, boolean pause) {
		int[] cps = text.codePoints().toArray();
		float[] u = new float[cps.length + 1];
		for (int k = 0; k < cps.length; k++) {
			u[k + 1] = u[k] + QatReveal.cost(cps[k], pause);
		}
		return u;
	}

	private static QatCodeEffect.Bound bind(String name, String params) {
		Map<String, String> p = new java.util.LinkedHashMap<>();
		for (String kv : params.isEmpty() ? new String[0] : params.split(" ")) {
			p.put(kv.substring(0, kv.indexOf('=')), kv.substring(kv.indexOf('=') + 1));
		}
		return QatCodeEffect.BUILTINS.get(name).bind(new QatSpec.Item(name, p));
	}

	@Test
	void spacesDoNotWait() {
		float[] u = units("가 나", true);
		assertEquals(0f, u[0]);
		assertEquals(1f, u[1]);   // 빈칸은 «가» 다음 자리
		assertEquals(1f, u[2]);   // «나» 는 빈칸을 기다리지 않는다
	}

	@Test
	void commaAndPeriodPause() {
		float[] u = units("a,b.c", true);
		assertEquals(1f, u[1]);
		assertEquals(5f, u[2]);   // 쉼표 1 + 3
		assertEquals(6f, u[3]);
		assertEquals(12f, u[4]);  // 마침표 1 + 5
		assertEquals(4f, QatReveal.cost('，', true));
		assertEquals(6f, QatReveal.cost('。', true));
		assertEquals(6f, QatReveal.cost('…', true));
	}

	@Test
	void pauseOff() {
		float[] u = units("a,b.c", false);
		assertEquals(4f, u[4]);
	}

	@Test
	void typedOneByOne() {
		// cps 10 — 0.1초에 한 글자 · 첫 글자는 바로
		assertTrue(QatReveal.sinceTyped(0.0, 0, 5, 10, 0, 0) >= 0);
		assertTrue(QatReveal.sinceTyped(0.05, 1, 5, 10, 0, 0) < 0);
		assertTrue(QatReveal.sinceTyped(0.10, 1, 5, 10, 0, 0) >= 0);
		assertTrue(QatReveal.sinceTyped(0.39, 4, 5, 10, 0, 0) < 0);
		assertEquals(0.5, QatReveal.sinceTyped(0.9, 4, 5, 10, 0, 0), 1e-9);
	}

	@Test
	void delayHoldsEverything() {
		assertTrue(QatReveal.sinceTyped(0.9, 0, 5, 10, 1, 0) < 0);
		assertTrue(QatReveal.sinceTyped(1.0, 0, 5, 10, 1, 0) >= 0);
	}

	@Test
	void loopRestarts() {
		// 5글자 · cps 10 → 0.5초에 다 치고 loop 1초를 둔다 → 한 바퀴 1.5초
		assertTrue(QatReveal.sinceTyped(1.4, 4, 5, 10, 0, 1) >= 0);
		assertTrue(QatReveal.sinceTyped(1.55, 1, 5, 10, 0, 1) < 0);
		assertTrue(QatReveal.sinceTyped(1.55, 0, 5, 10, 0, 1) >= 0);
		// loop 0 이면 끝까지 남는다
		assertTrue(QatReveal.sinceTyped(100, 4, 5, 10, 0, 0) >= 0);
	}

	@Test
	void scrambleRevealOrder() {
		// cps 10 · 글자 0 은 0.1초 · 글자 2 는 0.3초에 풀린다
		assertFalse(QatReveal.real(0.0, 0, 3, 10, 0, 0, true));
		assertTrue(QatReveal.real(0.1, 0, 3, 10, 0, 0, true));
		assertFalse(QatReveal.real(0.25, 2, 3, 10, 0, 0, true));
		assertTrue(QatReveal.real(0.3, 2, 3, 10, 0, 0, true));
		// 지연 중에는 모두 무작위
		assertFalse(QatReveal.real(0.5, 0, 3, 10, 1, 0, true));
	}

	@Test
	void scrambleHideIsReverse() {
		assertTrue(QatReveal.real(0.0, 0, 3, 10, 0, 0, false));
		assertFalse(QatReveal.real(0.1, 0, 3, 10, 0, 0, false));
		assertTrue(QatReveal.real(0.25, 2, 3, 10, 0, 0, false));
	}

	@Test
	void scrambleLoop() {
		// 3글자 · cps 10 → 0.3초에 다 풀고 loop 1초 → 한 바퀴 1.3초 · 1.35초면 다시 무작위
		assertTrue(QatReveal.real(1.2, 2, 3, 10, 0, 1, true));
		assertFalse(QatReveal.real(1.35, 0, 3, 10, 0, 1, true));
	}

	@Test
	void ranks() {
		assertEquals(0, QatReveal.rank(0, 0, 5));
		assertEquals(4, QatReveal.rank(1, 0, 5));
		assertEquals(0, QatReveal.rank(1, 4, 5));
		double r = QatReveal.rank(2, 3, 5);
		assertTrue(r >= 0 && r < 5);
		assertEquals(r, QatReveal.rank(2, 3, 5));   // 프레임마다 같은 차례
	}

	@Test
	void combinedWithTypewriter() {
		// 나타난 뒤 hold 0.25초에 풀린다
		assertFalse(QatReveal.realAfterTyped(0.1, 0.25, true));
		assertTrue(QatReveal.realAfterTyped(0.25, 0.25, true));
		assertTrue(QatReveal.realAfterTyped(0.1, 0.25, false));
	}

	@Test
	void seedIsStablePerStep() {
		assertEquals(QatReveal.seed(1.01, 20, 3), QatReveal.seed(1.04, 20, 3));
		assertNotEquals(QatReveal.seed(1.01, 20, 3), QatReveal.seed(1.06, 20, 3));
		assertNotEquals(QatReveal.seed(1.01, 20, 3), QatReveal.seed(1.01, 20, 4));
	}

	@Test
	void builtinsBind() {
		QatCodeEffect.Bound tw = bind("typewriter", "cps=5 loop=2");
		assertEquals(QatCodeEffect.Kind.TYPEWRITER, tw.kind);
		assertTrue(tw.reveals());
		assertEquals(5, tw.cps);
		assertEquals(2, tw.loop);
		assertTrue(tw.pause);
		assertEquals(0f, tw.margin());
		QatCodeEffect.Bound sc = bind("scramble", "mode=hide order=random");
		assertFalse(sc.reveal);
		assertEquals(2, sc.order);
		assertEquals(20, sc.rate);
		assertEquals(0.25, sc.hold);
		assertFalse(bind("glitch", "").reveals());
	}
}
