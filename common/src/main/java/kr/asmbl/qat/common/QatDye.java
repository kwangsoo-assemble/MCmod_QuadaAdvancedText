package kr.asmbl.qat.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 염색 축(dye) — 본문 색을 자리 · 시각의 함수로 바꾼다(plan 3-7).
 * <p>
 * 좌표는 도트(글 단위) — x 는 줄 안 자리, y 는 줄 위끝에서 아래로. yN 은 그 글자 칸 안의 높이(0 위 · 1 아래),
 * row 는 그 글자 칸을 8줄로 나눈 줄(위에서 0부터 · 금속만 쓴다 · 바닐라 8텍셀 글자면 텍셀 줄과 같다). 돌려주는 것은 0xRRGGBB — 알파는 그리는 쪽이 원래 색에서 가져간다.
 * <ul>
 * <li>rainbow — 1.21.8 레인보우: 색상 = 0.005·(x + y) − 시각 · 채도 0.7. 기본은 각도 45 · 한 바퀴 24글자(144도트 ≈ 0.005/도트) · 3초</li>
 * <li>gradient — 색 여럿을 오간다(c1 → … → cN → … → c1 이 len 글자 한 바퀴). angle 90 은 글자 칸 위 → 아래로 c1 → cN(1.21.8 그라데이션)</li>
 * <li>metal — 1.21.8 금속 넷(팔레트 2): 텍셀 줄 0 ~ 1 밝음 · 2 반짝 · 3 ~ 어두움</li>
 * <li>pulse — 색 여럿을 시간으로 오간다(글 전체가 같은 색)</li>
 * </ul>
 */
public final class QatDye {

	public enum Kind { RAINBOW, GRADIENT, METAL, PULSE }

	/** 한 글자의 도트 폭 — len(글자 수)을 도트로 바꿀 때 */
	public static final float CHAR = 6f;

	public final Kind kind;
	/** 흐름(바퀴/초 · 0 = 멈춤) */
	public final float f;
	/** 한 바퀴 도트 */
	public final float lenDots;
	public final float cos;
	public final float sin;
	public final float sat;
	public final float val;
	/** 오갈 색(0xRRGGBB) — 비었으면 [본문 색, 흰색] */
	private final int[] colors;
	public final boolean hsv;
	/** 금속 세 줄 — 밝음 · 반짝 · 어두움 */
	public final int light, mid, dark;

	private QatDye(Kind kind, float f, float lenDots, float angle, float sat, float val, int[] colors, boolean hsv,
				   int light, int mid, int dark) {
		this.kind = kind;
		this.f = f;
		this.lenDots = lenDots;
		double a = Math.toRadians(angle);
		this.cos = (float) Math.cos(a);
		this.sin = (float) Math.sin(a);
		this.sat = sat;
		this.val = val;
		this.colors = colors;
		this.hsv = hsv;
		this.light = light;
		this.mid = mid;
		this.dark = dark;
	}

	/** 모르는 이름이면 null */
	public static QatDye of(QatSpec.Item it) {
		if (it == null) {
			return null;
		}
		String n = it.name().toLowerCase(Locale.ROOT);
		switch (n) {
			case "rainbow" -> {
				return new QatDye(Kind.RAINBOW, f(it, 1.0 / 3), len(it, 24), (float) it.num("angle", 45),
					(float) clamp(it.num("sat", 0.7), 0, 1), (float) clamp(it.num("val", 1), 0, 1), new int[0], false, 0, 0, 0);
			}
			case "gradient" -> {
				return new QatDye(Kind.GRADIENT, f(it, 0), len(it, 12), (float) it.num("angle", 0), 1f, 1f,
					colors(it.str("colors", null)), it.num("hue", 0) != 0, 0, 0, 0);
			}
			case "pulse" -> {
				return new QatDye(Kind.PULSE, f(it, 0.5), 1f, 0f, 1f, 1f, colors(it.str("colors", null)), it.num("hue", 0) != 0, 0, 0, 0);
			}
			case "metal" -> {
				int[] m = metal(it);
				return new QatDye(Kind.METAL, 0f, 1f, 0f, 1f, 1f, new int[0], false, m[0], m[1], m[2]);
			}
			default -> {
				return null;
			}
		}
	}

	/** 금속 프리셋 — 1.21.8 팔레트 2(custom_1.glsl) 값 그대로 · light 를 주면 반짝은 +0.25 · 어두움은 ×0.7(apply_metalic) */
	private static int[] metal(QatSpec.Item it) {
		Integer l = rgbOf(it.str("light", null));
		if (l != null) {
			Integer m = rgbOf(it.str("mid", null));
			Integer d = rgbOf(it.str("dark", null));
			return new int[]{l, m != null ? m : add(l, 64), d != null ? d : mul(l, 0.7f)};
		}
		return switch (it.str("preset", "gold").toLowerCase(Locale.ROOT)) {
			case "silver" -> new int[]{0xC0E3EB, 0xF7F7F7, 0x8FB3BB};
			case "copper", "bronze" -> new int[]{0xF99E56, 0xF9C588, 0xDE6E12};
			case "gray", "grey" -> new int[]{0x575757, 0x747474, 0x484848};
			default -> new int[]{0xFFD850, 0xFFF9B2, 0xFFAA66};
		};
	}

	/** 금속은 줄마다 한 색 — 그리는 쪽이 글자 칸을 8줄로 나눠야 한다 */
	public boolean perRow() {
		return kind == Kind.METAL;
	}

	/** 글 전체가 같은 색 — 글자 하나에 한 번만 셈해도 된다 */
	public boolean uniform() {
		return kind == Kind.PULSE;
	}

	/**
	 * 그 자리 · 시각의 색(0xRRGGBB).
	 *
	 * @param base 원래 본문 색(0xRRGGBB) — colors 를 안 줬을 때 첫 색
	 */
	public int rgb(double t, float x, float y, float yN, int row, int base) {
		switch (kind) {
			case RAINBOW -> {
				double h = (x * cos + y * sin) / lenDots - f * t;
				return hsvToRgb((float) (h - Math.floor(h)), sat, val);
			}
			case METAL -> {
				return row < 2 ? light : row == 2 ? mid : dark;
			}
			case PULSE -> {
				return palette(f * t, base);
			}
			default -> {
				double p = x * cos / lenDots + sin * yN * 0.5 - f * t;
				return palette(p, base);
			}
		}
	}

	/** c1 → … → cN → … → c1 을 한 바퀴로(끊김 없이 돈다) */
	private int palette(double p, int base) {
		int[] cs = colors.length == 0 ? new int[]{base & 0xFFFFFF, 0xFFFFFF}
			: colors.length == 1 ? new int[]{base & 0xFFFFFF, colors[0]} : colors;
		double q = (p - Math.floor(p)) * 2;
		if (q > 1) {
			q = 2 - q;
		}
		double s = q * (cs.length - 1);
		int i = Math.min(cs.length - 2, (int) Math.floor(s));
		float k = (float) (s - i);
		return hsv ? lerpHsv(cs[i], cs[i + 1], k) : lerp(cs[i], cs[i + 1], k);
	}

	// ---- 색 셈 ----

	public static int hsvToRgb(float h, float s, float v) {
		// 1.21.8 common.glsl hsvToRgb 와 같은 꼴
		float r = rgbChannel(h + 1f, s, v);
		float g = rgbChannel(h + 2f / 3f, s, v);
		float b = rgbChannel(h + 1f / 3f, s, v);
		return (to255(r) << 16) | (to255(g) << 8) | to255(b);
	}

	private static float rgbChannel(float hk, float s, float v) {
		float fr = hk - (float) Math.floor(hk);
		float p = Math.abs(fr * 6f - 3f);
		float c = Math.max(0f, Math.min(1f, p - 1f));
		return v * (1f + (c - 1f) * s);
	}

	static int lerp(int a, int b, float k) {
		int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * k);
		int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * k);
		int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * k);
		return (r << 16) | (g << 8) | bl;
	}

	private static int lerpHsv(int a, int b, float k) {
		float[] ha = rgbToHsv(a);
		float[] hb = rgbToHsv(b);
		float dh = hb[0] - ha[0];
		if (dh > 0.5f) {
			dh -= 1f;
		} else if (dh < -0.5f) {
			dh += 1f;
		}
		float h = ha[0] + dh * k;
		return hsvToRgb(h - (float) Math.floor(h), ha[1] + (hb[1] - ha[1]) * k, ha[2] + (hb[2] - ha[2]) * k);
	}

	private static float[] rgbToHsv(int c) {
		float r = ((c >> 16) & 0xFF) / 255f;
		float g = ((c >> 8) & 0xFF) / 255f;
		float b = (c & 0xFF) / 255f;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float d = max - min;
		float h = 0f;
		if (d > 0f) {
			if (max == r) {
				h = ((g - b) / d) / 6f;
			} else if (max == g) {
				h = ((b - r) / d + 2f) / 6f;
			} else {
				h = ((r - g) / d + 4f) / 6f;
			}
			h -= (float) Math.floor(h);
		}
		return new float[]{h, max == 0f ? 0f : d / max, max};
	}

	private static int add(int c, int v) {
		return (Math.min(255, ((c >> 16) & 0xFF) + v) << 16) | (Math.min(255, ((c >> 8) & 0xFF) + v) << 8) | Math.min(255, (c & 0xFF) + v);
	}

	private static int mul(int c, float k) {
		return (Math.round(((c >> 16) & 0xFF) * k) << 16) | (Math.round(((c >> 8) & 0xFF) * k) << 8) | Math.round((c & 0xFF) * k);
	}

	private static int to255(float v) {
		return Math.max(0, Math.min(255, Math.round(v * 255f)));
	}

	private static Integer rgbOf(String s) {
		Integer c = QatShadowSpec.parseColor(s);
		return c == null ? null : c & 0xFFFFFF;
	}

	private static int[] colors(String s) {
		if (s == null || s.isBlank()) {
			return new int[0];
		}
		List<Integer> out = new ArrayList<>();
		for (String part : s.split(",")) {
			Integer c = rgbOf(part);
			if (c != null && out.size() < 16) {
				out.add(c);
			}
		}
		return out.stream().mapToInt(Integer::intValue).toArray();
	}

	private static float f(QatSpec.Item it, double def) {
		return (float) clamp(it.num("f", def), -20, 20);
	}

	private static float len(QatSpec.Item it, double def) {
		return (float) (clamp(it.num("len", def), 0.5, 1000) * CHAR);
	}

	private static double clamp(double v, double lo, double hi) {
		return v < lo ? lo : Math.min(v, hi);
	}
}
