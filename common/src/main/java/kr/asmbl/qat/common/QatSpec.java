package kr.asmbl.qat.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Style.insertion 에 실린 «qat:» 명세 하나를 풀어 둔 값.
 * 축 셋(effect 여럿 · shadow_type 하나 · dye 하나)과 scale · offset, 그리고 원래 삽입 글.
 * scale · offset 은 «안 적음» 을 NaN 으로 둔다 — 서버에서 바깥 태그와 합칠 때 안쪽이 적은 것만 이긴다.
 */
public final class QatSpec {

	public static final String PREFIX = "qat:";

	public static final QatSpec EMPTY = new QatSpec(List.of(), null, null, Float.NaN, Float.NaN, null);

	public final List<Item> effects;
	public final Item shadow;
	public final Item dye;
	public final float scale;
	public final float offset;
	/** 원래 삽입 글(Shift + 클릭) — 없으면 null */
	public final String original;

	public QatSpec(List<Item> effects, Item shadow, Item dye, float scale, float offset, String original) {
		this.effects = effects == null ? List.of() : List.copyOf(effects);
		this.shadow = shadow;
		this.dye = dye;
		this.scale = scale;
		this.offset = offset;
		this.original = original;
	}

	/** 그릴 때 쓰는 크기 — 안 적었으면 1 */
	public float scaleOr1() {
		return Float.isNaN(scale) ? 1f : scale;
	}

	/** 그릴 때 쓰는 위아래 자리 — 안 적었으면 0 */
	public float offsetOr0() {
		return Float.isNaN(offset) ? 0f : offset;
	}

	/** 효과 정보가 하나라도 있나(원래 삽입 글만 있는 것은 아니다) */
	public boolean hasVisual() {
		return !effects.isEmpty() || shadow != null || dye != null || !Float.isNaN(scale) || !Float.isNaN(offset);
	}

	/** shadow_type 을 적었나 — 이름이 무엇이든(vanilla · none 포함). 스프라이트 그림자 기본 «없음» 을 풀어 주는 표지 */
	public boolean shadowGiven() {
		return shadow != null;
	}

	/** 폭을 바꾸는가 — scale 하나만 폭을 바꾼다(effect 의 sx · sy 는 보이는 것만) */
	public boolean changesWidth() {
		return !Float.isNaN(scale) && scale != 1f;
	}

	public QatSpec withOriginal(String original) {
		return new QatSpec(effects, shadow, dye, scale, offset, original);
	}

	/**
	 * 바깥(this) 안에 안쪽(inner)을 겹친다 — effect 는 쌓이고(바깥 먼저) 나머지는 안쪽이 적은 것이 이긴다.
	 */
	public QatSpec merge(QatSpec inner) {
		if (inner == null) {
			return this;
		}
		List<Item> fx;
		if (effects.isEmpty()) {
			fx = inner.effects;
		} else if (inner.effects.isEmpty()) {
			fx = effects;
		} else {
			fx = new java.util.ArrayList<>(effects);
			fx.addAll(inner.effects);
		}
		return new QatSpec(fx,
			inner.shadow != null ? inner.shadow : shadow,
			inner.dye != null ? inner.dye : dye,
			!Float.isNaN(inner.scale) ? inner.scale : scale,
			!Float.isNaN(inner.offset) ? inner.offset : offset,
			inner.original != null ? inner.original : original);
	}

	@Override
	public String toString() {
		return QatSpecCodec.encode(this);
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof QatSpec s && QatSpecCodec.encode(this).equals(QatSpecCodec.encode(s));
	}

	@Override
	public int hashCode() {
		return QatSpecCodec.encode(this).hashCode();
	}

	/** 축 하나의 항목 — 이름 + 매개변수(적은 차례 그대로) */
	public record Item(String name, Map<String, String> params) {

		public Item {
			params = params == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(params));
		}

		public static Item of(String name) {
			return new Item(name, Map.of());
		}

		public String str(String key, String def) {
			String v = params.get(key);
			return v == null ? def : v;
		}

		/** 수 매개변수 — 못 읽으면 기본값 */
		public double num(String key, double def) {
			String v = params.get(key);
			if (v == null) {
				return def;
			}
			try {
				double d = Double.parseDouble(v.trim());
				return Double.isFinite(d) ? d : def;
			} catch (NumberFormatException e) {
				return def;
			}
		}
	}
}
