package kr.asmbl.qat.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * «qat:» 문자열 ↔ QatSpec.
 * <pre>
 * qat:&lt;항목&gt;;&lt;항목&gt;;…|&lt;원래 삽입 글&gt;
 * 항목 = effect=&lt;이름&gt; k=v k='공백 있는 값' | shadow_type=… | dye=… | scale=&lt;수&gt; | offset=&lt;수&gt;
 * </pre>
 * 작은따옴표 안의 공백 · ; · = 는 값의 일부다. 값에 | 와 작은따옴표는 쓸 수 없다(인코딩 때 지운다).
 * 모르는 축은 버린다 — 새 클라가 쓴 축을 옛 클라가 만나도 나머지는 산다.
 */
public final class QatSpecCodec {

	private QatSpecCodec() {
	}

	public static boolean isQat(String insertion) {
		return insertion != null && insertion.startsWith(QatSpec.PREFIX);
	}

	/** 효과 부분을 뗀 원래 삽입 글 — qat 가 아니면 그대로 · 원래 글이 없으면 null */
	public static String original(String insertion) {
		if (!isQat(insertion)) {
			return insertion;
		}
		int bar = findBar(insertion, QatSpec.PREFIX.length());
		if (bar < 0) {
			return null;
		}
		String o = insertion.substring(bar + 1);
		return o.isEmpty() ? null : o;
	}

	/** qat 가 아니면 null · 망가진 항목은 건너뛴다(예외를 던지지 않는다) */
	public static QatSpec parse(String insertion) {
		if (!isQat(insertion)) {
			return null;
		}
		int start = QatSpec.PREFIX.length();
		int bar = findBar(insertion, start);
		String body = bar < 0 ? insertion.substring(start) : insertion.substring(start, bar);
		String original = bar < 0 ? null : insertion.substring(bar + 1);
		if (original != null && original.isEmpty()) {
			original = null;
		}
		List<QatSpec.Item> effects = new ArrayList<>();
		QatSpec.Item shadow = null;
		QatSpec.Item dye = null;
		float scale = Float.NaN;
		float offset = Float.NaN;
		for (String part : splitOutsideQuotes(body, ';')) {
			int eq = part.indexOf('=');
			if (eq <= 0) {
				continue;
			}
			String axis = part.substring(0, eq).trim().toLowerCase(java.util.Locale.ROOT);
			String rest = part.substring(eq + 1).trim();
			switch (axis) {
				case "effect" -> {
					QatSpec.Item it = item(rest);
					if (it != null) {
						effects.add(it);
					}
				}
				case "shadow_type" -> {
					QatSpec.Item it = item(rest);
					if (it != null) {
						shadow = it;
					}
				}
				case "dye" -> {
					QatSpec.Item it = item(rest);
					if (it != null) {
						dye = it;
					}
				}
				case "scale" -> scale = number(rest, scale);
				case "offset" -> offset = number(rest, offset);
				default -> {
					// 모르는 축 — 버린다
				}
			}
		}
		return new QatSpec(effects, shadow, dye, scale, offset, original);
	}

	public static String encode(QatSpec s) {
		StringBuilder b = new StringBuilder(QatSpec.PREFIX);
		boolean first = true;
		for (QatSpec.Item e : s.effects) {
			first = appendItem(b, first, "effect", e);
		}
		if (s.shadow != null) {
			first = appendItem(b, first, "shadow_type", s.shadow);
		}
		if (s.dye != null) {
			first = appendItem(b, first, "dye", s.dye);
		}
		if (!Float.isNaN(s.scale)) {
			first = sep(b, first);
			b.append("scale=").append(fmt(s.scale));
		}
		if (!Float.isNaN(s.offset)) {
			first = sep(b, first);
			b.append("offset=").append(fmt(s.offset));
		}
		if (s.original != null) {
			b.append('|').append(s.original);
		}
		return b.toString();
	}

	private static boolean appendItem(StringBuilder b, boolean first, String axis, QatSpec.Item it) {
		sep(b, first);
		b.append(axis).append('=').append(clean(it.name()));
		for (Map.Entry<String, String> p : it.params().entrySet()) {
			String v = clean(p.getValue());
			b.append(' ').append(clean(p.getKey())).append('=');
			if (v.isEmpty() || v.indexOf(' ') >= 0 || v.indexOf(';') >= 0 || v.indexOf('=') >= 0) {
				b.append('\'').append(v).append('\'');
			} else {
				b.append(v);
			}
		}
		return false;
	}

	private static boolean sep(StringBuilder b, boolean first) {
		if (!first) {
			b.append(';');
		}
		return false;
	}

	private static String clean(String s) {
		return s == null ? "" : s.replace("|", "").replace("'", "");
	}

	private static String fmt(float f) {
		if (f == Math.rint(f) && Math.abs(f) < 1e7) {
			return Integer.toString((int) f);
		}
		return Float.toString(f);
	}

	private static float number(String s, float def) {
		try {
			float f = Float.parseFloat(s.trim());
			return Float.isFinite(f) ? f : def;
		} catch (NumberFormatException e) {
			return def;
		}
	}

	/** «이름 k=v k='v w'» — 이름이 없으면 null */
	static QatSpec.Item item(String s) {
		List<String> toks = splitOutsideQuotes(s, ' ');
		String name = null;
		Map<String, String> params = new LinkedHashMap<>();
		for (String t : toks) {
			t = t.trim();
			if (t.isEmpty()) {
				continue;
			}
			int eq = t.indexOf('=');
			if (name == null && eq < 0) {
				name = t.toLowerCase(java.util.Locale.ROOT);
				continue;
			}
			if (eq <= 0) {
				continue;
			}
			String k = t.substring(0, eq).trim();
			String v = t.substring(eq + 1).trim();
			if (v.length() >= 2 && v.charAt(0) == '\'' && v.charAt(v.length() - 1) == '\'') {
				v = v.substring(1, v.length() - 1);
			}
			params.put(k, v);
		}
		return name == null ? null : new QatSpec.Item(name, params);
	}

	/** 작은따옴표 밖의 첫 | — 없으면 -1 */
	private static int findBar(String s, int from) {
		boolean q = false;
		for (int i = from; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '\'') {
				q = !q;
			} else if (c == '|' && !q) {
				return i;
			}
		}
		return -1;
	}

	static List<String> splitOutsideQuotes(String s, char sep) {
		List<String> out = new ArrayList<>();
		boolean q = false;
		int last = 0;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '\'') {
				q = !q;
			} else if (c == sep && !q) {
				out.add(s.substring(last, i));
				last = i + 1;
			}
		}
		out.add(s.substring(last));
		return out;
	}
}
