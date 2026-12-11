package kr.asmbl.qat.paper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import kr.asmbl.qat.common.QatSpec;
import kr.asmbl.qat.common.QatSpecCodec;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.Context;
import net.kyori.adventure.text.minimessage.tag.Modifying;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * QAT MiniMessage 태그 — {@code <effect:wave:a=2>} · {@code <shadow_type:outline:w=1>} · {@code <dye:rainbow>}
 * · {@code <scale:2>} · {@code <offset:-3>} · {@code <qat:'effect=wave;scale=2'>}.
 * <p>
 * 감싼 구간의 컴포넌트마다 insertion 에 명세를 합친다(Modifying). Tag.styling 은 바깥 값을 모르므로 안쪽
 * {@code <insert>} 나 안쪽 QAT 태그와 합칠 수 없다. 파서는 안쪽 태그를 먼저 적용하므로 바깥은 이미 붙은
 * insertion 을 «안쪽» 으로 보고 합친다(effect 는 쌓이고 나머지는 안쪽이 이긴다 · 보통 insertion 은 원래 삽입 글 칸).
 */
public final class QatTags {

	private QatTags() {
	}

	private static final TagResolver RESOLVER = TagResolver.resolver(
		TagResolver.resolver("effect", (a, c) -> item("effect", a, c)),
		TagResolver.resolver("shadow_type", (a, c) -> item("shadow_type", a, c)),
		TagResolver.resolver("dye", (a, c) -> item("dye", a, c)),
		TagResolver.resolver("scale", (a, c) -> whole("scale=", a, c)),
		TagResolver.resolver("offset", (a, c) -> whole("offset=", a, c)),
		TagResolver.resolver("qat", (a, c) -> whole("", a, c)));

	public static TagResolver resolver() {
		return RESOLVER;
	}

	/** 바깥 명세를 이미 붙은 insertion 위에 합친 문자열 */
	public static String merge(QatSpec outer, String existing) {
		QatSpec inner = null;
		if (existing != null && !existing.isEmpty()) {
			inner = QatSpecCodec.isQat(existing) ? QatSpecCodec.parse(existing) : QatSpec.EMPTY.withOriginal(existing);
		}
		return QatSpecCodec.encode(outer.merge(inner));
	}

	private static Tag item(String axis, ArgumentQueue args, Context ctx) {
		String name = args.popOr(() -> "<" + axis + "> needs a name, e.g. <" + axis + ":name>").value().trim();
		if (name.isEmpty()) {
			throw ctx.newException("<" + axis + "> needs a name", args);
		}
		Map<String, String> params = new LinkedHashMap<>();
		while (args.hasNext()) {
			String kv = args.pop().value();
			int eq = kv.indexOf('=');
			if (eq <= 0) {
				throw ctx.newException("<" + axis + "> arguments are key=value, got '" + kv + "'", args);
			}
			params.put(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
		}
		QatSpec.Item it = new QatSpec.Item(name.toLowerCase(Locale.ROOT), params);
		QatSpec spec = switch (axis) {
			case "effect" -> new QatSpec(List.of(it), null, null, Float.NaN, Float.NaN, null);
			case "shadow_type" -> new QatSpec(List.of(), it, null, Float.NaN, Float.NaN, null);
			default -> new QatSpec(List.of(), null, it, Float.NaN, Float.NaN, null);
		};
		return new Apply(spec);
	}

	private static Tag whole(String axisPrefix, ArgumentQueue args, Context ctx) {
		String v = args.popOr(() -> "missing value").value();
		QatSpec spec = QatSpecCodec.parse(QatSpec.PREFIX + axisPrefix + v);
		if (spec == null || (!spec.hasVisual() && spec.original == null)) {
			throw ctx.newException("not a QAT value: '" + v + "'", args);
		}
		return new Apply(spec);
	}

	/** 감싼 컴포넌트마다 insertion 을 합친다 — 자식은 파서가 따로 부르므로 떼고 돌려준다 */
	private record Apply(QatSpec spec) implements Modifying {
		@Override
		public Component apply(Component current, int depth) {
			Component bare = current.children(List.of());
			// 맨 위(depth 0)는 늘 합친 값을 가진다 · 아래에서 insertion 이 없는 조각은 이미 합친 조상 값을 물려받게 둔다
			// (따로 박으면 안쪽 <insert> 아래 글자가 «원래 삽입 글» 을 잃는다)
			if (depth > 0 && current.insertion() == null) {
				return bare;
			}
			return bare.insertion(merge(spec, current.insertion()));
		}
	}
}
