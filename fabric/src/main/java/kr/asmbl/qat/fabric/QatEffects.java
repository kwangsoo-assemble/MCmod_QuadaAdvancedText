package kr.asmbl.qat.fabric;

import kr.asmbl.qat.common.QatBuiltins;
import kr.asmbl.qat.common.QatCodeEffect;
import kr.asmbl.qat.common.QatEffectDef;

import java.util.HashMap;
import java.util.Map;

/**
 * 이름 → 효과. 수식 효과(QatBuiltins)와 코드 효과(QatCodeEffect · 띠 그리기)를 따로 두고,
 * 리소스팩 qat_effects/*.json 이 더하고 같은 이름은 덮는다(한 이름은 한쪽에만 — 나중에 읽은 쪽이 다른 쪽 것을 지운다).
 * 바꿀 때는 새 표를 통째로 갈아 끼운다(그리는 중에 반쯤 바뀐 표를 보지 않게) · generation 이 올라 명세 캐시가 비워진다.
 * 기본 묶음은 클래스가 처음 쓰일 때 만든다 — 모드 초기화와 첫 리소스 불러오기 중 무엇이 먼저 와도 같다.
 */
public final class QatEffects {

	private static final Map<String, QatEffectDef> BUILTINS = Map.copyOf(QatBuiltins.compileAll(
		(name, msg) -> QuadaAdvancedText.LOG.warn("built-in effect {} failed: {}", name, msg)));
	private static volatile Map<String, QatEffectDef> defs = BUILTINS;
	private static volatile Map<String, QatCodeEffect.Def> codes = QatCodeEffect.BUILTINS;
	private static volatile int generation = 1;

	private QatEffects() {
	}

	public static int builtinCount() {
		return BUILTINS.size() + QatCodeEffect.BUILTINS.size();
	}

	/** 기본 묶음 위에 리소스팩 것을 얹은 표로 바꾼다 */
	public static void reload(Map<String, QatEffectDef> packFormulas, Map<String, QatCodeEffect.Def> packCodes) {
		Map<String, QatEffectDef> f = new HashMap<>(BUILTINS);
		Map<String, QatCodeEffect.Def> c = new HashMap<>(QatCodeEffect.BUILTINS);
		for (Map.Entry<String, QatEffectDef> e : packFormulas.entrySet()) {
			c.remove(e.getKey());
			f.put(e.getKey(), e.getValue());
		}
		for (Map.Entry<String, QatCodeEffect.Def> e : packCodes.entrySet()) {
			f.remove(e.getKey());
			c.put(e.getKey(), e.getValue());
		}
		defs = Map.copyOf(f);
		codes = Map.copyOf(c);
		generation++;
	}

	public static int size() {
		return defs.size() + codes.size();
	}

	public static int generation() {
		return generation;
	}

	/** 수식 효과 — «wave» · «quada_advanced_text:wave» 둘 다 · 없으면 null */
	public static QatEffectDef get(String name) {
		return lookup(defs, name);
	}

	/** 코드 효과 — 없으면 null */
	public static QatCodeEffect.Def code(String name) {
		return lookup(codes, name);
	}

	private static <T> T lookup(Map<String, T> m, String name) {
		T e = m.get(name);
		if (e == null && name.startsWith(QuadaAdvancedText.MOD_ID + ":")) {
			e = m.get(name.substring(QuadaAdvancedText.MOD_ID.length() + 1));
		}
		return e;
	}
}
