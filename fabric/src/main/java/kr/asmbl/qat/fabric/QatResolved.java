package kr.asmbl.qat.fabric;

import kr.asmbl.qat.common.QatEffectDef;
import kr.asmbl.qat.common.QatExpr;
import kr.asmbl.qat.common.QatSpec;
import kr.asmbl.qat.common.QatSpecCodec;
import kr.asmbl.qat.common.QatTransform;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * insertion 문자열 하나를 그릴 준비가 된 꼴로 — 효과 이름을 정의에 묶고 크기 · 자리를 정리해 둔다.
 * 같은 문자열은 캐시에서 꺼낸다(글자마다 · 프레임마다 다시 풀지 않는다).
 */
public final class QatResolved {

	private static final Map<String, QatResolved> CACHE = new ConcurrentHashMap<>();
	private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
	private static int cacheGeneration = -1;

	public final QatSpec spec;
	public final QatEffectDef.Bound[] effects;
	/** 폭을 바꾸는 크기(0.25 ~ 8) · 위아래 자리(도트) */
	public final float scale, offset;
	/** 효과가 글자 칸 밖으로 나가는 최대 도트 */
	public final float margin;

	private QatResolved(QatSpec spec, QatEffectDef.Bound[] effects, float margin) {
		this.spec = spec;
		this.effects = effects;
		this.scale = Math.max(0.25f, Math.min(8f, spec.scaleOr1()));
		this.offset = Math.max(-256f, Math.min(256f, spec.offsetOr0()));
		this.margin = margin;
	}

	/** 효과 정보가 없는 insertion 이면 null — 바닐라로 그린다 */
	public static QatResolved of(String insertion) {
		if (!QatSpecCodec.isQat(insertion)) {
			return null;
		}
		int gen = QatEffects.generation();
		if (gen != cacheGeneration || CACHE.size() > 2048) {
			CACHE.clear();
			cacheGeneration = gen;
		}
		QatResolved r = CACHE.get(insertion);
		if (r == null) {
			r = resolve(insertion);
			CACHE.put(insertion, r);
		}
		return r.spec.hasVisual() ? r : null;
	}

	private static QatResolved resolve(String insertion) {
		QatSpec spec = QatSpecCodec.parse(insertion);
		List<QatEffectDef.Bound> list = new ArrayList<>();
		float margin = 0;
		for (QatSpec.Item it : spec.effects) {
			QatEffectDef def;
			if (it.name().equals("expr")) {
				try {
					def = QatEffectDef.inline(it);
				} catch (QatExpr.ParseException e) {
					warn("expr:" + it.params(), "expression error: " + e.getMessage());
					continue;
				}
			} else {
				def = QatEffects.get(it.name());
				if (def == null) {
					warn(it.name(), "unknown effect");
					continue;
				}
			}
			list.add(def.bind(it));
			margin = Math.max(margin, def.margin);
		}
		return new QatResolved(spec, list.toArray(new QatEffectDef.Bound[0]), margin);
	}

	private static void warn(String key, String msg) {
		if (WARNED.size() < 256 && WARNED.add(key)) {
			QuadaAdvancedText.LOG.warn("{}: {}", msg, key);
		}
	}

	/** 이 글자 · 이 시각의 효과 변형을 out 에 쌓는다 */
	public void apply(double t, int index, float x, int cp, QatTransform out) {
		out.reset();
		long frame = QatClock.frame(t);
		for (QatEffectDef.Bound b : effects) {
			b.apply(t, index, x, cp, frame, out);
		}
	}

	/** 폭을 바꾸는 크기를 건 한 글자 폭 — 크기 1 이면 바닐라 그대로 · 아니면 글자마다 정수로 올린다(plan 3-3) */
	public static float advance(float vanilla, float scale) {
		return scale == 1f ? vanilla : (float) Math.ceil(vanilla * scale);
	}
}
