package kr.asmbl.qat.common;

import java.util.Locale;

/**
 * 그림자 축 `shadow_type` 하나를 그릴 수 있게 푼 꼴(설계 3-5).
 * 거리는 도트(바닐라 글꼴 텍셀 1칸) 단위 · 색은 ARGB.
 */
public final class QatShadowSpec {

	public enum Kind {
		/** 바닐라 그림자 그대로 */
		VANILLA,
		/** 그림자 패스 없음 */
		NONE,
		/** 한 패스 (w, 0) */
		HORIZONTAL,
		/** 한 패스 (0, w) */
		VERTICAL,
		/** 8방향 테두리 · 너비 w */
		OUTLINE,
		/** 후광 — 반경 r 안 여러 겹 · 바깥으로 옅어진다 */
		GLOW,
		/** 빛나는 표지판 테두리 — 8방향 · 너비는 그 글자의 도트 1칸 */
		SIGN_GLOW
	}

	/** 후광 반경 상한(도트) — 겹 수만큼 패스가 늘어 비싸다(research 14절) */
	public static final double GLOW_MAX_RADIUS = 6;

	public final Kind kind;
	/** 너비 · 거리(도트) */
	public final float w;
	/** c 를 적었나 — false 면 그리는 쪽이 바닐라 shadow_color → 본문 ¼ 차례로 고른다 */
	public final boolean hasColor;
	/** c 의 ARGB(6자리면 알파 255) */
	public final int color;
	/** 색 알파에 곱하는 배율 0 ~ 1 */
	public final float alpha;
	/** 후광 반경 · 부드러움 0 ~ 1 · 맥동(초당 번) · 깜박임(50ms 걸음마다 어두워질 확률) */
	public final float r, soft, pulse, flicker;

	private QatShadowSpec(Kind kind, float w, boolean hasColor, int color, float alpha, float r, float soft, float pulse, float flicker) {
		this.kind = kind;
		this.w = w;
		this.hasColor = hasColor;
		this.color = color;
		this.alpha = alpha;
		this.r = r;
		this.soft = soft;
		this.pulse = pulse;
		this.flicker = flicker;
	}

	/** 모르는 이름이면 null */
	public static QatShadowSpec of(QatSpec.Item it) {
		if (it == null) {
			return null;
		}
		String name = it.name().toLowerCase(Locale.ROOT);
		Kind kind;
		double w = it.num("w", 1);
		switch (name) {
			case "vanilla" -> kind = Kind.VANILLA;
			case "none" -> kind = Kind.NONE;
			case "horizontal" -> kind = Kind.HORIZONTAL;
			case "vertical" -> kind = Kind.VERTICAL;
			case "outline" -> kind = Kind.OUTLINE;
			// 기본 글꼴 도트 기준 고정 폭 — 두꺼운 = 1도트(outline 과 같다) · 얇은 = ½도트 (🙋 «기본 폰트를 기준으로 같은 폭, 얇은 폭으로 고정된 폭»)
			case "thick_outline" -> {
				kind = Kind.OUTLINE;
				w = it.num("w", 1);
			}
			case "thin_outline" -> {
				kind = Kind.OUTLINE;
				w = it.num("w", 0.5);
			}
			case "glow" -> kind = Kind.GLOW;
			case "sign_glow" -> kind = Kind.SIGN_GLOW;
			default -> {
				return null;
			}
		}
		String c = it.str("c", null);
		Integer argb = parseColor(c);
		return new QatShadowSpec(kind,
			(float) clamp(w, 0, 8),
			argb != null, argb == null ? 0 : argb,
			(float) clamp(it.num("alpha", 1), 0, 1),
			(float) clamp(it.num("r", 3), 0, GLOW_MAX_RADIUS),
			(float) clamp(it.num("soft", 0.5), 0, 1),
			(float) clamp(it.num("pulse", 0), 0, 20),
			(float) clamp(it.num("flicker", 0), 0, 1));
	}

	/** 글자 칸 밖으로 나가는 최대 도트 */
	public float margin() {
		return switch (kind) {
			case VANILLA, SIGN_GLOW -> 1f;
			case NONE -> 0f;
			case HORIZONTAL, VERTICAL, OUTLINE -> w;
			case GLOW -> r;
		};
	}

	/** «#RRGGBB» · «#AARRGGBB» · «RRGGBB» — 못 읽으면 null */
	public static Integer parseColor(String s) {
		if (s == null) {
			return null;
		}
		String h = s.trim();
		if (h.startsWith("#")) {
			h = h.substring(1);
		}
		try {
			if (h.length() == 6) {
				return 0xFF000000 | Integer.parseInt(h, 16);
			}
			if (h.length() == 8) {
				return (int) Long.parseLong(h, 16);
			}
		} catch (NumberFormatException e) {
			return null;
		}
		return null;
	}

	private static double clamp(double v, double lo, double hi) {
		return v < lo ? lo : Math.min(v, hi);
	}
}
