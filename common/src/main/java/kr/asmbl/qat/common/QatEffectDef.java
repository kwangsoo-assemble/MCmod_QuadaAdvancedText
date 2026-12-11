package kr.asmbl.qat.common;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 수식 효과 하나 — 효과 데이터 파일(qat_effects/*.json) 또는 글에 적은 «effect=expr …» 에서 온다.
 * 채널 식은 만들 때 한 번 해석한다 · 글의 매개변수는 bind 때 칸에 넣는다.
 */
public final class QatEffectDef {

	/** QatTransform.add 의 채널 번호 차례 */
	public static final String[] CHANNELS = {"dx", "dy", "rot", "sx", "sy", "shear", "alpha", "bright", "pivot_y"};

	public final String name;
	public final float margin;
	private final String[] paramNames;
	private final double[] paramDefaults;
	private final QatExpr[] channels;

	private QatEffectDef(String name, float margin, String[] paramNames, double[] paramDefaults, QatExpr[] channels) {
		this.name = name;
		this.margin = margin;
		this.paramNames = paramNames;
		this.paramDefaults = paramDefaults;
		this.channels = channels;
	}

	/**
	 * @param params   매개변수 이름 → 기본값(적은 차례)
	 * @param channels 채널 이름 → 식 · 모르는 채널은 버린다
	 */
	public static QatEffectDef compile(String name, Map<String, Double> params, Map<String, String> channels, float margin)
		throws QatExpr.ParseException {
		Map<String, Double> ps = params == null ? Map.of() : new LinkedHashMap<>(params);
		String[] names = ps.keySet().toArray(new String[0]);
		double[] defs = new double[names.length];
		Map<String, Integer> slots = new HashMap<>();
		for (int k = 0; k < names.length; k++) {
			defs[k] = ps.get(names[k]);
			slots.put(names[k], QatExpr.FIXED + k);
		}
		QatExpr[] chs = new QatExpr[CHANNELS.length];
		boolean any = false;
		for (int c = 0; c < CHANNELS.length; c++) {
			String src = channels == null ? null : channels.get(CHANNELS[c]);
			if (src != null && !src.isBlank()) {
				try {
					chs[c] = QatExpr.compile(src, slots);
				} catch (QatExpr.ParseException e) {
					throw new QatExpr.ParseException(name + "." + CHANNELS[c] + ": " + e.getMessage());
				}
				any = true;
			}
		}
		if (!any) {
			throw new QatExpr.ParseException(name + ": 채널 식이 하나도 없다");
		}
		return new QatEffectDef(name, Math.max(0f, Math.min(64f, margin)), names, defs, chs);
	}

	/**
	 * 글에 적은 «effect=expr dy='…' a=2» — 채널 이름인 키는 식, 나머지는 매개변수(수).
	 */
	public static QatEffectDef inline(QatSpec.Item item) throws QatExpr.ParseException {
		Map<String, Double> params = new LinkedHashMap<>();
		Map<String, String> chs = new HashMap<>();
		float margin = 2f;
		for (Map.Entry<String, String> e : item.params().entrySet()) {
			String k = e.getKey();
			if (k.equals("margin")) {
				margin = (float) item.num("margin", 2);
			} else if (isChannel(k)) {
				chs.put(k, e.getValue());
			} else {
				params.put(k, item.num(k, 0));
			}
		}
		return compile("expr", params, chs, margin);
	}

	private static boolean isChannel(String k) {
		for (String c : CHANNELS) {
			if (c.equals(k)) {
				return true;
			}
		}
		return false;
	}

	/** 글의 매개변수를 칸에 넣은 묶음 — 글자마다 apply */
	public Bound bind(QatSpec.Item item) {
		double[] v = new double[QatExpr.FIXED + paramNames.length];
		for (int k = 0; k < paramNames.length; k++) {
			v[QatExpr.FIXED + k] = item == null ? paramDefaults[k] : item.num(paramNames[k], paramDefaults[k]);
		}
		return new Bound(this, v);
	}

	public static final class Bound {
		public final QatEffectDef def;
		private final double[] vars;

		Bound(QatEffectDef def, double[] vars) {
			this.def = def;
			this.vars = vars;
		}

		/**
		 * @param t     초
		 * @param i     글자 순번
		 * @param x     줄 안 자리(도트)
		 * @param cp    코드포인트
		 * @param frame 50ms 프레임 번호
		 */
		public void apply(double t, int i, double x, int cp, long frame, QatTransform out) {
			// vars 는 Bound 마다 하나 — 렌더 스레드에서만 돈다
			vars[QatExpr.T] = t;
			vars[QatExpr.I] = i;
			vars[QatExpr.X] = x;
			vars[QatExpr.CP] = cp;
			vars[QatExpr.FRAME] = frame;
			QatExpr[] chs = def.channels;
			for (int c = 0; c < chs.length; c++) {
				if (chs[c] != null) {
					out.add(c, chs[c].eval(vars));
				}
			}
		}
	}
}
