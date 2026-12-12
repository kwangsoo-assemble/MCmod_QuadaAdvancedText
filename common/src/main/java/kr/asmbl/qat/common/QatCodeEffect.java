package kr.asmbl.qat.common;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 식으로는 못 쓰는 효과 — 글자를 가로 띠로 나눠 줄마다 값을 주거나(글리치 조각 · 리퀴드 · 노이즈) 잔상 패스를 더한다(크로매틱).
 * 계산만 한다 — 그리기는 클라(QatGlyph)가 QatBands 를 읽어 한다.
 * <p>
 * 이름 붙은 정의(Def)는 «종류 + 매개변수 기본값» 이다 — 리소스팩 qat_effects/*.json 의 {"code": "glitch", "params": {…}} 가
 * 같은 이름을 덮거나 새 이름을 더한다(예: glitch_digital = glitch 의 slice 판).
 * 1.21.8 rad_text 값은 GameTime(1 = 1,200초)을 초로 옮긴 것이다(설계 plan 6절).
 */
public final class QatCodeEffect {

	public enum Kind {
		GLITCH, CHROMATIC, LIQUID, NOISE,
		/** 타자기 · 난독화 풀기 — 띠를 쓰지 않고 글자를 숨기거나 바꾼다(클라 accept 가 QatReveal 로) */
		TYPEWRITER, SCRAMBLE;

		public static Kind of(String s) {
			try {
				return s == null ? null : valueOf(s.trim().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException e) {
				return null;
			}
		}
	}

	private QatCodeEffect() {
	}

	/** 이름 붙은 코드 효과 — 종류 + 매개변수 기본값(글의 k=v 가 덮는다) */
	public record Def(String name, Kind kind, Map<String, String> defaults) {

		public Def {
			defaults = Map.copyOf(defaults);
		}

		public Bound bind(QatSpec.Item item) {
			Map<String, String> p = new LinkedHashMap<>(defaults);
			p.putAll(item.params());
			return new Bound(kind, new QatSpec.Item(name, p));
		}
	}

	/** 기본 묶음 — 이름 → 정의 */
	public static final Map<String, Def> BUILTINS;

	static {
		Map<String, Def> m = new LinkedHashMap<>();
		// 1.21.8 «글리치 보통» — 초당 약 27걸음 · 30% 가로 ±offset · 15% 세로 ±offset/4
		m.put("glitch", def("glitch", Kind.GLITCH, "mode=line f=26.7 offset=2 p=0.3 py=0.15"));
		// 띠 조각 밀림 — 조각 셋 · 밀린 조각에 빨강 / 청록 번짐
		m.put("glitch_digital", def("glitch_digital", Kind.GLITCH,
			"mode=slice f=12 p=0.35 slices=3 shift=2 jitter=0.25 blink=0.003 chroma=1"));
		// 좌우 잔상 · 흔들림 초당 10걸음
		m.put("chromatic", def("chromatic", Kind.CHROMATIC, "dist=0.5 jit=0.3 f=10 base=white"));
		// 매끈한 일렁임 — 1.21.8 apply_liquid 식 그대로(T = GameTime·1000 → 초당 0.833 라디안 · 밀림 a 텍셀 · 위상 k1 · k2 는 아틀라스 UV 배율)
		m.put("liquid", def("liquid", Kind.LIQUID, "a=1 f=0.833 k1=40 k2=25"));
		// TV 잡음 — 줄 · 글자마다 밝기 0.85 ~ 1.15 · 초당 1.25걸음
		m.put("noise", def("noise", Kind.NOISE, "f=1.25 min=0.85 max=1.15 a=1"));
		// 한 글자씩 — 초당 20글자 · 빈칸은 바로 · 쉼표 3 · 마침표 5 글자분 쉼(brief 2절)
		m.put("typewriter", def("typewriter", Kind.TYPEWRITER, "cps=20 delay=0 pause=1 loop=0"));
		// 같은 폭 무작위 글자 → 진짜 글자 · 초당 20글자 풀림 · 무작위 글자는 초당 20번 바뀜 · 타자기와 겹치면 나온 뒤 0.25초에 풀림
		m.put("scramble", def("scramble", Kind.SCRAMBLE, "mode=reveal cps=20 delay=0 order=ltr rate=20 loop=0 hold=0.25"));
		BUILTINS = java.util.Collections.unmodifiableMap(m);
	}

	private static Def def(String name, Kind kind, String params) {
		Map<String, String> p = new LinkedHashMap<>();
		for (String kv : params.split(" ")) {
			int eq = kv.indexOf('=');
			p.put(kv.substring(0, eq), kv.substring(eq + 1));
		}
		return new Def(name, kind, p);
	}

	/** 매개변수를 묶은 코드 효과 하나 */
	public static final class Bound {
		public final Kind kind;
		private final boolean slice;
		private final boolean tint;
		private final double f, offset, p, py, shift, jitter, blink, chroma, dist, jit, a, k1, k2, min, max;
		private final int slices;
		/** 타자기 · 난독화 풀기 */
		public final double cps, delay, loop, rate, hold;
		public final boolean pause, reveal;
		/** 0 왼쪽부터 · 1 오른쪽부터 · 2 무작위 */
		public final int order;

		Bound(Kind kind, QatSpec.Item it) {
			this.kind = kind;
			this.slice = "slice".equalsIgnoreCase(it.str("mode", "line"));
			this.tint = "tint".equalsIgnoreCase(it.str("base", "white"));
			this.f = clamp(it.num("f", 1), 0, 200);
			this.offset = clamp(it.num("offset", 2), -64, 64);
			this.p = clamp(it.num("p", 0.3), 0, 1);
			this.py = clamp(it.num("py", 0.15), 0, 1);
			this.slices = (int) clamp(Math.round(it.num("slices", 3)), 2, 5);
			this.shift = clamp(it.num("shift", 2), -64, 64);
			this.jitter = clamp(it.num("jitter", 0), 0, 16);
			this.blink = clamp(it.num("blink", 0), 0, 1);
			this.chroma = clamp(it.num("chroma", 0), 0, 16);
			this.dist = clamp(it.num("dist", 0.5), 0, 16);
			this.jit = clamp(it.num("jit", 0.3), 0, 16);
			this.a = clamp(it.num("a", 1), -64, 64);
			this.k1 = it.num("k1", 40);
			this.k2 = it.num("k2", 25);
			this.min = clamp(it.num("min", 0.85), 0, 4);
			this.max = clamp(it.num("max", 1.15), 0, 4);
			this.cps = clamp(it.num("cps", 20), 1, 200);
			this.delay = clamp(it.num("delay", 0), 0, 600);
			this.loop = clamp(it.num("loop", 0), 0, 600);
			this.rate = clamp(it.num("rate", 20), 0, 60);
			this.hold = clamp(it.num("hold", 0.25), 0, 60);
			this.pause = it.num("pause", 1) != 0;
			this.reveal = !"hide".equalsIgnoreCase(it.str("mode", "reveal"));
			String o = it.str("order", "ltr");
			this.order = "rtl".equalsIgnoreCase(o) ? 1 : "random".equalsIgnoreCase(o) ? 2 : 0;
		}

		/** 글자를 숨기거나 바꾸는 효과(타자기 · 난독화 풀기) — 띠 그리기에 넣지 않는다 */
		public boolean reveals() {
			return kind == Kind.TYPEWRITER || kind == Kind.SCRAMBLE;
		}

		/** 효과가 글자 칸 밖으로 나가는 최대 도트(배경 · 잘림 범위) */
		public float margin() {
			return (float) switch (kind) {
				case GLITCH -> Math.max(Math.abs(offset), Math.abs(shift) + jitter + chroma * 0.5);
				case CHROMATIC -> dist + jit;
				case LIQUID -> Math.abs(a);
				case NOISE -> Math.abs(a) * 0.25;
				case TYPEWRITER, SCRAMBLE -> 0;
			};
		}

		/**
		 * @param t     초
		 * @param i     글자 순번
		 * @param x     줄 안 자리(도트)
		 * @param tr    글자 하나 통째 변형(글리치 line 의 튐 · 블링크)
		 * @param bands 띠마다 값 — rows 는 부르는 쪽이 reset 으로 정해 둔다
		 */
		public void apply(double t, int i, double x, QatTransform tr, QatBands bands) {
			int rows = bands.rows;
			switch (kind) {
				case GLITCH -> {
					long step = (long) Math.floor(t * f);
					if (!slice) {
						if (h(step, i, 1) < p) {
							tr.add(0, (h(step, i, 2) * 2 - 1) * offset);
						}
						if (h(step, i, 3) < py) {
							tr.add(1, (h(step, i, 4) * 2 - 1) * offset * 0.25);
						}
						return;
					}
					if (blink > 0 && h(step, i, 30) < blink) {
						tr.add(6, 0);
						return;
					}
					long frame = (long) Math.floor(t * 20);
					float jx = jitter == 0 ? 0f : (float) ((h(frame, i, 20) * 2 - 1) * jitter);
					boolean event = h(step, i, 1) < p;
					for (int k = 0; k < rows; k++) {
						float d = jx;
						if (event) {
							int b = k * slices / rows;
							double sh = (h(step, i, 10 + b) * 2 - 1) * shift;
							d += (float) sh;
							if (chroma > 0 && Math.abs(sh) > 0.25) {
								bands.chromaRow[k] = 1f;
							}
						}
						bands.dx[k] += d;
					}
					if (event && chroma > 0) {
						bands.chroma = Math.max(bands.chroma, (float) (chroma * 0.5));
					}
					bands.active = true;
				}
				case CHROMATIC -> {
					double s = t * f;
					bands.chroma = Math.max(bands.chroma, (float) dist);
					bands.chromaJx += (float) ((QatExpr.noise(s + i * 1.3) - 0.5) * 2 * jit);
					bands.chromaJy += (float) ((QatExpr.noise(s * 0.7 + i * 2.1 + 40) - 0.5) * jit);
					bands.chromaTint |= tint;
					for (int k = 0; k < rows; k++) {
						bands.chromaRow[k] = Math.max(bands.chromaRow[k], 1f);
					}
					bands.active = true;
				}
				case LIQUID -> {
					// 줄마다 통째 밀면 화소가 계단으로 찢어진다 — 비틀기 값만 두고 격자 꼭짓점은 그리는 쪽이 옮긴다
					bands.warp = true;
					bands.warpA = (float) a;
					bands.warpT = t * f;
					bands.warpK1 = (float) k1;
					bands.warpK2 = (float) k2;
					bands.active = true;
				}
				case NOISE -> {
					// 1.21.8 apply_noise — 걸음마다 줄 · 칸을 ±0.5텍셀 밀고 밝기는 글 전체가 같이(글자 순번을 안 쓴다)
					long step = (long) Math.floor(t * f);
					float b = (float) (min + (max - min) * h(step, 0, 100));
					for (int k = 0; k < rows; k++) {
						bands.bright[k] *= b;
					}
					if (a != 0) {
						bands.grid = true;
						for (int k = 0; k < rows; k++) {
							bands.nx[k] += (float) ((h(step, i, 200 + k) - 0.5) * a);
						}
						for (int c = 0; c < QatBands.MAX_COLS; c++) {
							bands.ny[c] += (float) ((h(step, i, 300 + c) - 0.5) * a);
						}
					}
					bands.active = true;
				}
				case TYPEWRITER, SCRAMBLE -> {
				}
			}
		}
	}

	/** (걸음 · 글자 · 갈래) 로 정해지는 0 ~ 1 — 같은 프레임 · 같은 글자는 본문 · 그림자 · 잔상이 같은 값 */
	static double h(long step, int i, int salt) {
		long z = step * 0x9E3779B97F4A7C15L + i * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		z ^= z >>> 31;
		return (z >>> 11) * 0x1.0p-53;
	}

	private static double clamp(double v, double lo, double hi) {
		return v < lo ? lo : Math.min(v, hi);
	}
}
