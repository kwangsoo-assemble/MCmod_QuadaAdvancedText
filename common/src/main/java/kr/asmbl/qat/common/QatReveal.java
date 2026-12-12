package kr.asmbl.qat.common;

/**
 * 타자기 · 난독화 풀기의 시간 계산 — 상태가 없다. 시작 시각 · 글자 차례 · 앞 글자까지 쌓인 몫은 부르는 쪽(클라)이 준다.
 * 설계: 하네스 projects/mc_repositories/design/QAT_타자기_난독화풀기/brief.md
 */
public final class QatReveal {

	private QatReveal() {
	}

	/**
	 * 타자기 — 이 글자를 친 뒤 다음 글자까지의 몫(글자 단위).
	 * 빈칸은 기다리지 않는다(0) · 쉼표 꼴은 3글자분 · 마침표 꼴은 5글자분을 더 쉰다(pause 가 꺼져 있으면 1).
	 */
	public static float cost(int cp, boolean pause) {
		if (cp == ' ' || cp == 0x3000 || Character.isWhitespace(cp)) {
			return 0f;
		}
		if (!pause) {
			return 1f;
		}
		return switch (cp) {
			case ',', ';', ':', 0x3001, 0xFF0C, 0xFF1B, 0xFF1A -> 4f;
			case '.', '!', '?', 0x2026, 0x3002, 0xFF01, 0xFF1F -> 6f;
			default -> 1f;
		};
	}

	/**
	 * 타자기 — 이 글자가 나타난 뒤 흐른 초. 음수면 아직 안 나왔다.
	 *
	 * @param elapsed 글을 받은 뒤 흐른 초
	 * @param units   이 글자 앞까지 쌓인 몫
	 * @param total   글 전체 몫(loop 의 한 바퀴를 잴 때만 쓴다)
	 * @param loop    0 = 한 번 · 0 보다 크면 다 친 뒤 그 초만큼 두었다가 처음부터
	 */
	public static double sinceTyped(double elapsed, float units, float total, double cps, double delay, double loop) {
		double e = elapsed - delay;
		if (e < 0) {
			return -1;
		}
		if (loop > 0) {
			e %= total / cps + loop;
		}
		return e - units / cps;
	}

	/**
	 * 난독화 풀기(혼자) — 진짜 글자를 보이나.
	 *
	 * @param rank  풀리는 차례(0 부터 · 무작위 차례면 소수)
	 * @param count 글자 수(loop 의 한 바퀴를 잴 때만 쓴다)
	 * @param reveal true = 무작위 → 진짜(풀기) · false = 진짜 → 무작위(감추기)
	 */
	public static boolean real(double elapsed, double rank, int count, double cps, double delay, double loop, boolean reveal) {
		double e = elapsed - delay;
		if (e >= 0 && loop > 0) {
			e %= count / cps + loop;
		}
		boolean done = e >= 0 && e * cps >= rank + 1;
		return reveal == done;
	}

	/** 난독화 풀기를 타자기와 겹쳤을 때 — 글자가 나타난 뒤 hold 초가 지나면 풀린다(감추기면 그때 감춘다) */
	public static boolean realAfterTyped(double sinceTyped, double hold, boolean reveal) {
		return reveal == (sinceTyped >= hold);
	}

	/** 풀리는 차례 — 0 왼쪽부터 · 1 오른쪽부터 · 2 무작위(글자 번호로 정해져 프레임마다 안 바뀐다) */
	public static double rank(int order, int k, int count) {
		return switch (order) {
			case 1 -> Math.max(0, count - 1 - k);
			case 2 -> QatCodeEffect.h(0, k, 500) * Math.max(1, count);
			default -> k;
		};
	}

	/** 무작위 글자 씨앗 — 같은 걸음 · 같은 글자는 테두리 8벌 · 그림자가 같은 글자를 고른다 */
	public static long seed(double seconds, double rate, int k) {
		long step = (long) Math.floor(seconds * rate);
		return Double.doubleToLongBits(QatCodeEffect.h(step, k, 700));
	}
}
