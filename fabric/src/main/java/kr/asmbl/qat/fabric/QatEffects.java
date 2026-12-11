package kr.asmbl.qat.fabric;

import kr.asmbl.qat.common.QatBuiltins;
import kr.asmbl.qat.common.QatEffectDef;

import java.util.HashMap;
import java.util.Map;

/**
 * 이름 → 수식 효과. 기본 묶음(QatBuiltins · 코드)에 리소스팩 qat_effects/*.json 이 더하고 같은 이름은 덮는다.
 * 바꿀 때는 새 표를 통째로 갈아 끼운다(그리는 중에 반쯤 바뀐 표를 보지 않게) · generation 이 올라 명세 캐시가 비워진다.
 * 기본 묶음은 클래스가 처음 쓰일 때 만든다 — 모드 초기화와 첫 리소스 불러오기 중 무엇이 먼저 와도 같다.
 */
public final class QatEffects {

	private static final Map<String, QatEffectDef> BUILTINS = Map.copyOf(QatBuiltins.compileAll(
		(name, msg) -> QuadaAdvancedText.LOG.warn("built-in effect {} failed: {}", name, msg)));
	private static volatile Map<String, QatEffectDef> defs = BUILTINS;
	private static volatile int generation = 1;

	private QatEffects() {
	}

	public static int builtinCount() {
		return BUILTINS.size();
	}

	/** 기본 묶음 위에 리소스팩 것을 얹은 표로 바꾼다 */
	public static void reload(Map<String, QatEffectDef> fromPacks) {
		Map<String, QatEffectDef> m = new HashMap<>(BUILTINS);
		m.putAll(fromPacks);
		defs = Map.copyOf(m);
		generation++;
	}

	public static int size() {
		return defs.size();
	}

	public static int generation() {
		return generation;
	}

	/** «wave» · «quada_advanced_text:wave» 둘 다 — 없으면 null */
	public static QatEffectDef get(String name) {
		Map<String, QatEffectDef> d = defs;
		QatEffectDef e = d.get(name);
		if (e == null && name.startsWith(QuadaAdvancedText.MOD_ID + ":")) {
			e = d.get(name.substring(QuadaAdvancedText.MOD_ID.length() + 1));
		}
		return e;
	}
}
