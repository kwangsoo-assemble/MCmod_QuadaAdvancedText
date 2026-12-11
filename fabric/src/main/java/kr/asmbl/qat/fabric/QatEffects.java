package kr.asmbl.qat.fabric;

import kr.asmbl.qat.common.QatBuiltins;
import kr.asmbl.qat.common.QatEffectDef;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 이름 → 수식 효과. 기본 묶음(QatBuiltins)에 리소스팩 qat_effects/*.json 이 더하고 덮는다(T5).
 * 바뀌면 generation 이 올라 명세 캐시가 비워진다.
 */
public final class QatEffects {

	private static final Map<String, QatEffectDef> DEFS = new ConcurrentHashMap<>();
	private static volatile int generation;

	private QatEffects() {
	}

	public static void init() {
		DEFS.clear();
		DEFS.putAll(QatBuiltins.compileAll((name, msg) -> QuadaAdvancedText.LOG.warn("built-in effect {} failed: {}", name, msg)));
		generation++;
	}

	public static int size() {
		return DEFS.size();
	}

	public static int generation() {
		return generation;
	}

	/** «wave» · «quada_advanced_text:wave» 둘 다 — 없으면 null */
	public static QatEffectDef get(String name) {
		QatEffectDef d = DEFS.get(name);
		if (d == null && name.startsWith(QuadaAdvancedText.MOD_ID + ":")) {
			d = DEFS.get(name.substring(QuadaAdvancedText.MOD_ID.length() + 1));
		}
		return d;
	}
}
