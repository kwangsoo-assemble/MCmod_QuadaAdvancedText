package kr.asmbl.qat.fabric;

import kr.asmbl.qat.common.QatBands;
import kr.asmbl.qat.common.QatCodeEffect;
import kr.asmbl.qat.common.QatDye;
import kr.asmbl.qat.common.QatEffectDef;
import kr.asmbl.qat.common.QatExpr;
import kr.asmbl.qat.common.QatShadowSpec;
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
	/** 띠 그리기 효과(글리치 · 크로매틱 · 리퀴드 · 노이즈) — 비었으면 바닐라 사각형 하나로 그린다 */
	public final QatCodeEffect.Bound[] codes;
	/** 그림자 축 — null 이면 바닐라 그림자 그대로 */
	public final QatShadowSpec shadow;
	/** 염색 — null 이면 본문 색 그대로 */
	public final QatDye dye;
	/** 폭을 바꾸는 크기(0.25 ~ 8) · 위아래 자리(도트) */
	public final float scale, offset;
	/** 효과가 글자 칸 밖으로 나가는 최대 도트 */
	public final float margin;
	/** 타자기 · 난독화 풀기 — null 이면 없음(띠 효과 목록에는 넣지 않는다) */
	public final QatCodeEffect.Bound typewriter, scramble;

	private QatResolved(QatSpec spec, QatEffectDef.Bound[] effects, QatCodeEffect.Bound[] codes, QatShadowSpec shadow, QatDye dye, float margin,
						QatCodeEffect.Bound typewriter, QatCodeEffect.Bound scramble) {
		this.spec = spec;
		this.effects = effects;
		this.codes = codes;
		this.shadow = shadow;
		this.dye = dye;
		this.scale = Math.max(0.25f, Math.min(8f, spec.scaleOr1()));
		this.offset = Math.max(-256f, Math.min(256f, spec.offsetOr0()));
		this.margin = margin;
		this.typewriter = typewriter;
		this.scramble = scramble;
	}

	/** 효과 정보가 없는 insertion 이면 null — 바닐라로 그린다 */
	public static QatResolved of(String insertion) {
		if (!QatSpecCodec.isQat(insertion) || QatConfig.mode == QatConfig.Mode.OFF) {
			return null;
		}
		int gen = QatEffects.generation() * 31 + QatConfig.generation();
		if (gen != cacheGeneration || CACHE.size() > 2048) {
			QatPerf.cacheClear(CACHE.size(), gen == cacheGeneration);
			CACHE.clear();
			cacheGeneration = gen;
		}
		QatResolved r = CACHE.get(insertion);
		if (r == null) {
			QatPerf.cacheMiss();
			r = resolve(insertion);
			CACHE.put(insertion, r);
		}
		return r.spec.hasVisual() ? r : null;
	}

	private static QatResolved resolve(String insertion) {
		QatSpec spec = QatSpecCodec.parse(insertion);
		List<QatEffectDef.Bound> list = new ArrayList<>();
		List<QatCodeEffect.Bound> codes = new ArrayList<>();
		QatCodeEffect.Bound typewriter = null, scramble = null;
		float margin = 0;
		// 색만 — 움직임(수식 효과 · 띠 효과)을 뺀다
		boolean motion = QatConfig.mode != QatConfig.Mode.COLOR_ONLY;
		for (QatSpec.Item it : motion ? spec.effects : List.<QatSpec.Item>of()) {
			QatEffectDef def;
			if (it.name().equals("expr")) {
				try {
					def = QatEffectDef.inline(it);
				} catch (QatExpr.ParseException e) {
					warn("expr:" + it.params(), "expression error: " + e.getMessage());
					continue;
				}
			} else if (QatEffects.code(it.name()) != null) {
				QatCodeEffect.Bound cb = QatEffects.code(it.name()).bind(it);
				if (cb.kind == QatCodeEffect.Kind.TYPEWRITER) {
					typewriter = cb;
					continue;
				}
				if (cb.kind == QatCodeEffect.Kind.SCRAMBLE) {
					scramble = cb;
					continue;
				}
				codes.add(cb);
				margin = Math.max(margin, cb.margin());
				continue;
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
		QatShadowSpec shadow = QatShadowSpec.of(spec.shadow);
		if (spec.shadow != null && shadow == null) {
			warn("shadow_type=" + spec.shadow.name(), "unknown shadow type");
		}
		if (shadow != null && shadow.kind == QatShadowSpec.Kind.VANILLA) {
			shadow = null;
		}
		if (shadow != null) {
			margin = Math.max(margin, shadow.margin());
		}
		QatDye dye = QatDye.of(spec.dye);
		if (spec.dye != null && dye == null) {
			warn("dye=" + spec.dye.name(), "unknown dye");
		}
		return new QatResolved(spec, list.toArray(new QatEffectDef.Bound[0]), codes.toArray(new QatCodeEffect.Bound[0]), shadow, dye, margin,
			typewriter, scramble);
	}

	private static void warn(String key, String msg) {
		if (QatConfig.logUnknown && WARNED.size() < 256 && WARNED.add(key)) {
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

	/** 띠 효과를 쌓는다 — bands.rows 는 부르는 쪽이 reset 으로 정해 둔다 · 글자 통째 변형(글리치 튐)은 out 에 더한다 */
	public void applyBands(double t, int index, float x, QatTransform out, QatBands bands) {
		for (QatCodeEffect.Bound c : codes) {
			c.apply(t, index, x, out, bands);
		}
	}

	/** 폭을 바꾸는 크기를 건 한 글자 폭 — 크기 1 이면 바닐라 그대로 · 아니면 글자마다 정수로 올린다(plan 3-3) */
	public static float advance(float vanilla, float scale) {
		return scale == 1f ? vanilla : (float) Math.ceil(vanilla * scale);
	}
}
