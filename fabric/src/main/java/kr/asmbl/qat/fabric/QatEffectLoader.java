package kr.asmbl.qat.fabric;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kr.asmbl.qat.common.QatCodeEffect;
import kr.asmbl.qat.common.QatEffectDef;
import kr.asmbl.qat.common.QatExpr;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 리소스팩 assets/&lt;ns&gt;/qat_effects/&lt;이름&gt;.json 을 읽는다(F3 + T · 팩 바꾸기 때마다).
 * 이름은 파일 이름 — quada_advanced_text 네임스페이스면 그대로, 아니면 «ns:이름».
 * 수식 효과: {"params": {"a": 1}, "margin": 2, "channels": {"dy": "sin(t) * a"}}
 * 코드 효과: {"code": "glitch", "params": {"mode": "slice", "shift": 3}} — glitch · chromatic · liquid · noise · typewriter · scramble 의 기본값을 바꾼 이름
 * 틀린 파일은 그것만 빠지고 경고 한 줄.
 */
public final class QatEffectLoader implements ResourceManagerReloadListener {

	public static final QatEffectLoader INSTANCE = new QatEffectLoader();
	private static final String DIR = "qat_effects";

	private QatEffectLoader() {
	}

	@Override
	public String getName() {
		return "QuadaAdvancedText effects";
	}

	@Override
	public void onResourceManagerReload(ResourceManager rm) {
		Map<String, QatEffectDef> formulas = new LinkedHashMap<>();
		Map<String, QatCodeEffect.Def> codes = new LinkedHashMap<>();
		int failed = 0;
		for (Map.Entry<Identifier, Resource> e : rm.listResources(DIR, id -> id.getPath().endsWith(".json")).entrySet()) {
			Identifier id = e.getKey();
			String path = id.getPath();
			String base = path.substring(DIR.length() + 1, path.length() - ".json".length());
			String name = QuadaAdvancedText.MOD_ID.equals(id.getNamespace()) ? base : id.getNamespace() + ":" + base;
			try (Reader r = e.getValue().openAsReader()) {
				JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
				if (o.has("code")) {
					codes.put(name, parseCode(name, o));
				} else {
					formulas.put(name, parse(name, o));
				}
			} catch (Exception ex) {
				failed++;
				QuadaAdvancedText.LOG.warn("effect file {} ({}) skipped: {}", id, e.getValue().sourcePackId(), ex.getMessage());
			}
		}
		QatEffects.reload(formulas, codes);
		QuadaAdvancedText.LOG.info("QuadaAdvancedText effects — {} from resource packs ({} failed) · {} total",
			formulas.size() + codes.size(), failed, QatEffects.size());
	}

	static QatEffectDef parse(String name, JsonObject o) throws QatExpr.ParseException {
		Map<String, Double> params = new LinkedHashMap<>();
		if (o.has("params")) {
			for (Map.Entry<String, JsonElement> p : o.getAsJsonObject("params").entrySet()) {
				params.put(p.getKey(), p.getValue().getAsDouble());
			}
		}
		Map<String, String> channels = new LinkedHashMap<>();
		if (o.has("channels")) {
			for (Map.Entry<String, JsonElement> c : o.getAsJsonObject("channels").entrySet()) {
				// 수 하나(«pivot_y»: 0)도 식으로 받는다
				channels.put(c.getKey(), c.getValue().getAsString());
			}
		}
		float margin = o.has("margin") ? o.get("margin").getAsFloat() : 0f;
		return QatEffectDef.compile(name, params, channels, margin);
	}

	static QatCodeEffect.Def parseCode(String name, JsonObject o) {
		String code = o.get("code").getAsString();
		QatCodeEffect.Kind kind = QatCodeEffect.Kind.of(code);
		if (kind == null) {
			throw new IllegalArgumentException("unknown code effect «" + code + "» (glitch · chromatic · liquid · noise · typewriter · scramble)");
		}
		// 종류의 기본 이름(glitch …) 값 위에 이 파일 값을 얹는다
		Map<String, String> params = new LinkedHashMap<>();
		QatCodeEffect.Def base = QatCodeEffect.BUILTINS.get(kind.name().toLowerCase(java.util.Locale.ROOT));
		if (base != null) {
			params.putAll(base.defaults());
		}
		if (o.has("params")) {
			for (Map.Entry<String, JsonElement> p : o.getAsJsonObject("params").entrySet()) {
				params.put(p.getKey(), p.getValue().getAsString());
			}
		}
		return new QatCodeEffect.Def(name, kind, params);
	}
}
