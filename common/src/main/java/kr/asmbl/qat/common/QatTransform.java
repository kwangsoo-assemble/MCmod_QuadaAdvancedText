package kr.asmbl.qat.common;

/**
 * 글자 하나 · 한 프레임의 보이는 변형 — 폭 · 다음 글자 자리는 바꾸지 않는다.
 * 여러 효과는 자리 · 회전 · 기울임을 더하고 크기 · 알파 · 밝기를 곱한다.
 */
public final class QatTransform {

	public float dx, dy, rot, sx, sy, shear, alpha, bright;
	/** 크기 · 회전 축의 높이(글자 위끝에서 도트) — NaN 이면 기본(글자 칸 가운데) */
	public float pivotY;

	public QatTransform() {
		reset();
	}

	public void reset() {
		dx = dy = rot = shear = 0f;
		sx = sy = alpha = bright = 1f;
		pivotY = Float.NaN;
	}

	public boolean isIdentity() {
		return dx == 0 && dy == 0 && rot == 0 && shear == 0 && sx == 1 && sy == 1 && alpha == 1 && bright == 1;
	}

	/** 채널 번호 — QatEffectDef.CHANNELS 와 같은 차례 */
	public void add(int ch, double v) {
		if (!Double.isFinite(v)) {
			return;
		}
		float f = (float) v;
		switch (ch) {
			case 0 -> dx += clamp(f, 256);
			case 1 -> dy += clamp(f, 256);
			case 2 -> rot += f;
			case 3 -> sx *= clamp(f, 64);
			case 4 -> sy *= clamp(f, 64);
			case 5 -> shear += clamp(f, 64);
			case 6 -> alpha *= Math.max(0f, Math.min(1f, f));
			case 7 -> bright *= Math.max(0f, Math.min(8f, f));
			case 8 -> pivotY = clamp(f, 256);
			default -> {
			}
		}
	}

	private static float clamp(float f, float lim) {
		return Math.max(-lim, Math.min(lim, f));
	}
}
