package kr.asmbl.qat.fabric;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** QatPerf — 꺼져 있으면 아무것도 안 쌓이고 · 켜면 칸마다 쌓인다 · 재는 중에는 다시 못 켠다 */
class PerfTest {

	@AfterEach
	void off() {
		QatPerf.active = false;
		QatPerf.reset();
	}

	private static void touchAll() {
		QatPerf.draw(QatPerf.start());
		QatPerf.glowDraw(QatPerf.start());
		QatPerf.accept(QatPerf.start(), true);
		QatPerf.accept(QatPerf.start(), false);
		QatPerf.glowPrep(QatPerf.start(), true);
		QatPerf.glowPrep(QatPerf.start(), false);
		QatPerf.glowBaked();
		QatPerf.glowReadback();
		QatPerf.cacheMiss();
		QatPerf.cacheClear(2049, true);
		QatPerf.frame();
		QatPerf.tick();
	}

	private static long sum() {
		return QatPerf.drawNs + QatPerf.glowDrawNs + QatPerf.acceptNs + QatPerf.glowPrepNs
			+ QatPerf.glyphs + QatPerf.glowQuads + QatPerf.accepts + QatPerf.vanillaAccepts
			+ QatPerf.glowRequests + QatPerf.glowAdvances + QatPerf.glowBakes + QatPerf.glowReadbacks
			+ QatPerf.cacheMisses + QatPerf.cacheClears + QatPerf.cacheClearsFull + QatPerf.cacheClearedEntries + QatPerf.cacheClearMax
			+ QatPerf.frames + QatPerf.ticks + QatPerf.allocBytes + QatPerf.allocFrames;
	}

	@Test
	void offAccumulatesNothing() {
		QatPerf.reset();
		assertFalse(QatPerf.active);
		assertEquals(0L, QatPerf.start());
		for (int i = 0; i < 1000; i++) {
			touchAll();
		}
		assertEquals(0L, sum());
	}

	@Test
	void onAccumulatesEachSlot() {
		assertTrue(QatPerf.begin(60, null, null));
		assertFalse(QatPerf.begin(60, null, null), "already measuring");
		touchAll();
		touchAll();
		assertEquals(2, QatPerf.glyphs);
		assertEquals(2, QatPerf.glowQuads);
		assertEquals(2, QatPerf.accepts);
		assertEquals(2, QatPerf.vanillaAccepts);
		assertEquals(2, QatPerf.glowRequests);
		assertEquals(2, QatPerf.glowAdvances);
		assertEquals(2, QatPerf.glowBakes);
		assertEquals(2, QatPerf.glowReadbacks);
		assertEquals(2, QatPerf.cacheMisses);
		assertEquals(2, QatPerf.cacheClears);
		assertEquals(2, QatPerf.cacheClearsFull);
		assertEquals(4098, QatPerf.cacheClearedEntries);
		assertEquals(2049, QatPerf.cacheClearMax);
		assertEquals(2, QatPerf.frames);
		assertEquals(2, QatPerf.ticks);
		assertTrue(QatPerf.active, "60 s not over yet");
		String table = QatPerf.report(1.0, false);
		assertTrue(table.contains("draw_ms") && table.contains("cacheClear") && table.contains("alloc_KB"), table);
		assertTrue(QatPerf.summary().contains("glyphs/frame"));
	}
}
