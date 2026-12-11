package kr.asmbl.qat.fabric;

/**
 * 효과 시간 — 클라 실시간 초(double). 게임 시간 · 틱이 아니라 일시정지 · 서버 렉에도 흐른다(plan 9절 F).
 * double 로 두어 오래 켜 둬도 sin 이 계단지지 않는다(research 13절 함정 3).
 */
public final class QatClock {

	private static final long T0 = System.nanoTime();

	private QatClock() {
	}

	public static double seconds() {
		return (System.nanoTime() - T0) * 1e-9;
	}

	/** rnd() 가 쓰는 50ms 프레임 번호 */
	public static long frame(double seconds) {
		return (long) Math.floor(seconds * 20.0);
	}
}
