package kr.asmbl.qat.common;

import java.util.Arrays;

/**
 * 글자 하나를 가로 띠(텍셀 줄)로 나눠 그릴 때 줄마다 다른 값 — 코드 효과(글리치 · 리퀴드 · 노이즈 · 크로매틱)가 채운다.
 * 렌더 스레드에서 하나를 돌려 쓴다(글자마다 새로 만들지 않는다).
 */
public final class QatBands {

	public static final int MAX_ROWS = 32;
	public static final int MAX_COLS = 32;

	/** 이번 글자의 띠 수(1 ~ MAX_ROWS) */
	public int rows;
	/** 띠마다 가로 밀림(도트) */
	public final float[] dx = new float[MAX_ROWS];
	/** 띠마다 밝기 · 알파 배율 */
	public final float[] bright = new float[MAX_ROWS];
	public final float[] alpha = new float[MAX_ROWS];
	/** 띠마다 크로매틱 잔상 세기(0 = 없음 · 1 = chroma 거리 그대로) */
	public final float[] chromaRow = new float[MAX_ROWS];
	/** 크로매틱 잔상 거리(도트) · 흔들림 — 0 이면 잔상 패스를 안 그린다 */
	public float chroma;
	public float chromaJx;
	public float chromaJy;
	/** true 면 잔상 색을 글자 색에 곱한다(tint) · false 면 흰 바탕(1.21.8 기본) */
	public boolean chromaTint;
	/** 띠 값이 하나라도 바뀌었나 — false 면 바닐라 사각형 하나로 그려도 같다 */
	public boolean active;
	/**
	 * 리퀴드 비틀기 — 1.21.8 식 그대로 아틀라스 UV 를 위상으로 쓴다(글자마다 위상이 달라진다).
	 * 그리는 쪽이 글자를 1도트 격자로 나눠 꼭짓점을 옮긴다 — 이웃 칸이 꼭짓점을 같이 써서 끊김 없이 휜다.
	 * 밀림(텍셀) = (sin(v·k1 + T)·cos(u·k2 − 0.7T), cos(u·k1 − T)·sin(v·k2 + 0.7T)) × warpA
	 */
	public boolean warp;
	public float warpA;
	public double warpT;
	public float warpK1;
	public float warpK2;
	/**
	 * 노이즈 격자 — 1.21.8 apply_noise 처럼 줄마다 가로 · 칸(텍셀 열)마다 세로로 민다(텍셀 단위).
	 * 줄 밀림은 줄에만 · 칸 밀림은 칸에만 걸려 같은 칸의 줄끼리는 세로로 벌어지지 않는다.
	 */
	public boolean grid;
	public final float[] nx = new float[MAX_ROWS];
	public final float[] ny = new float[MAX_COLS];

	public void reset(int rows) {
		this.rows = Math.max(1, Math.min(MAX_ROWS, rows));
		Arrays.fill(dx, 0, this.rows, 0f);
		Arrays.fill(bright, 0, this.rows, 1f);
		Arrays.fill(alpha, 0, this.rows, 1f);
		Arrays.fill(chromaRow, 0, this.rows, 0f);
		chroma = 0f;
		chromaJx = 0f;
		chromaJy = 0f;
		chromaTint = false;
		active = false;
		warp = false;
		warpA = 0f;
		grid = false;
		Arrays.fill(nx, 0f);
		Arrays.fill(ny, 0f);
	}
}
