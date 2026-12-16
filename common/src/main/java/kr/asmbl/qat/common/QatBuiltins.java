package kr.asmbl.qat.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 모드가 싣는 기본 수식 효과 — 리소스팩의 qat_effects/&lt;이름&gt;.json 이 같은 이름으로 덮는다.
 * 1.21.8 rad_text 값은 GameTime(1 = 1,200초)을 초로 옮긴 것이다(설계 plan 6절).
 * 화면 y 는 아래로 자란다 — 위로 솟는 것은 dy 가 음수.
 */
public final class QatBuiltins {

	private QatBuiltins() {
	}

	/** 이름 → (매개변수 기본값 · 채널 식 · margin) */
	public record Source(Map<String, Double> params, Map<String, String> channels, float margin) {
	}

	public static final Map<String, Source> ALL;

	static {
		Map<String, Source> m = new LinkedHashMap<>();
		// ── 1.21.8 0x10 ~ 0x1F ──
		// 한 주기 ≈ 1초 · 위아래 1도트 · 글자마다 위상이 밀린다
		m.put("wave", src("a=1 w=0.1 f=6.25", 2,
			"dy", "sin(x * w - t * f) * a"));
		// 글자가 차례로 솟았다 내려앉는다 — 5τ 마다 한 바퀴 중 첫 τ 만 움직인다
		m.put("iterate", src("a=1 w=0.4 f=15 space=1", 2,
			"dy", "mod(x * w - t * f, 5 * space * tau) < tau ? -(0.5 - 0.5 * cos(mod(x * w - t * f, 5 * space * tau))) * a : 0"));
		// 같은 위상으로 세로축 한 바퀴 뒤집기
		m.put("flip", src("w=0.4 f=15 space=1", 1,
			"sx", "cos(tau * min(mod(x * w - t * f, 5 * space * tau) / tau, 1))"));
		// 위쪽이 좌우로 기운다 · 축 높이 y 에서 세로 크기가 smin ~ smax 를 오간다(기본은 안 바뀜)
		// 1.21.8 Skewing 꼴: f=0.667 y=8 smin=0.556 smax=1.25 sf=1.33 — 1/sy 가 코사인으로 오가는 것도 그 셰이더 셈 그대로
		m.put("skew", src("a=1 f=1.33 y=4 smin=1 smax=1 sf=1.33", 4,
			"shear", "sin(tau * t * f) * a",
			"sy", "1 / mix(1 / max(smin, 0.05), 1 / max(smax, 0.05), 0.5 - 0.5 * cos(tau * t * sf))",
			"pivot_y", "y"));
		// 1 ~ 1.43배로 커졌다 작아진다 · 아래쪽 축
		m.put("grow", src("f=10.67", 4,
			"sx", "1 / (0.85 + 0.15 * sin(t * f))",
			"sy", "1 / (0.85 + 0.15 * sin(t * f))",
			"pivot_y", "5"));
		// 초당 약 27걸음 떨림
		m.put("shake", src("a=1 f=26.7", 2,
			"dx", "(noise(i * 7.31 + t * f) - 0.5) * 2 * a",
			"dy", "(noise(i * 3.17 + 50 + t * f) - 0.5) * 2 * a"));
		// 숨쉬듯 투명 · 주기 p 초
		m.put("fade", src("p=2 min=0", 0,
			"alpha", "mix(min, 1, 0.5 + 0.5 * sin(tau * t / p))"));
		// 깜박 · 주기 p 초
		m.put("blink", src("p=0.75", 0,
			"alpha", "sin(tau * t / p) < 0 ? 0 : 1"));
		// ── Embers 위키에서 고른 것(구성만 참고 · 식은 새로 씀) · 🙋 «바운싱, 원 …» ──
		m.put("bounce", src("a=3 f=5 w=0.35", 4,
			"dy", "-abs(sin(t * f - i * w)) * a"));
		m.put("circle", src("a=1 f=4 w=0.6", 2,
			"dx", "cos(t * f - i * w) * a",
			"dy", "sin(t * f - i * w) * a"));
		m.put("turbulence", src("a=1.5 r=10 f=6", 3,
			"dx", "(noise(i * 5.3 + t * f) - 0.5) * 2 * a",
			"dy", "(noise(i * 2.9 + 31 + t * f) - 0.5) * 2 * a",
			"rot", "(noise(i * 1.7 + 77 + t * f) - 0.5) * 2 * r"));
		// 짧고 빠른 무작위 비틀기
		m.put("wiggle", src("a=12 f=12", 2,
			"rot", "(noise(i * 3.1 + t * f) - 0.5) * 2 * a"));
		// 글자 가운데를 축으로 좌우 흔들기
		m.put("swing", src("a=15 f=4 w=0.5", 2,
			"rot", "sin(t * f - i * w) * a"));
		// 글자 위끝에 매달려 흔들리기
		m.put("pendulum", src("a=20 f=3 w=0.3", 3,
			"rot", "sin(t * f - i * w) * a",
			"pivot_y", "0"));
		// 밝기 맥박
		m.put("pulse", src("a=0.35 p=1.5 w=0", 0,
			"bright", "1 + a * sin(tau * t / p - i * w)"));
		ALL = java.util.Collections.unmodifiableMap(m);
	}

	private static Source src(String params, float margin, String... channels) {
		Map<String, Double> p = new LinkedHashMap<>();
		for (String kv : params.split(" ")) {
			int eq = kv.indexOf('=');
			p.put(kv.substring(0, eq), Double.parseDouble(kv.substring(eq + 1)));
		}
		Map<String, String> c = new LinkedHashMap<>();
		for (int k = 0; k + 1 < channels.length; k += 2) {
			c.put(channels[k], channels[k + 1]);
		}
		return new Source(p, c, margin);
	}

	/** 기본 효과를 모두 해석한다 — 식이 틀렸으면 그 이름만 빠진다 */
	public static Map<String, QatEffectDef> compileAll(java.util.function.BiConsumer<String, String> onError) {
		Map<String, QatEffectDef> out = new LinkedHashMap<>();
		for (Map.Entry<String, Source> e : ALL.entrySet()) {
			Source s = e.getValue();
			try {
				out.put(e.getKey(), QatEffectDef.compile(e.getKey(), s.params(), s.channels(), s.margin()));
			} catch (QatExpr.ParseException ex) {
				onError.accept(e.getKey(), ex.getMessage());
			}
		}
		return out;
	}
}
