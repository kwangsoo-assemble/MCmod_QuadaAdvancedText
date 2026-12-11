package kr.asmbl.qat.fabric;

/**
 * 빛나는 표지판 테두리 벌의 가로 밀림(-1 · 0 · 1 × 그림자 칸) — 글을 준비하는 스레드(렌더 스레드)에서만 읽고 쓴다.
 * 효과 위상(식의 x)은 이 밀림을 뺀 자리로 계산해 테두리 8벌이 본문과 함께 움직이게 한다.
 */
public final class QatOutline {

	public static int dx;

	private QatOutline() {
	}
}
