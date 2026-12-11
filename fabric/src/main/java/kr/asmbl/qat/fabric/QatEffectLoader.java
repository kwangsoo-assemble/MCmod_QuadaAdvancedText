package kr.asmbl.qat.fabric;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
 * 꼴: {"params": {"a": 1}, "margin": 2, "channels": {"dy": "sin(t) * a"}} — 틀린 파일은 그것만 빠지고 경고 한 줄.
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
		Map<String, QatEffectDef> loaded = new LinkedHashMap<>();
		int failed = 0;
		for (Map.Entry<Identifier, Resource> e : rm.listResources(DIR, id -> id.getPath().endsWith(".json")).entrySet()) {
			Identifier id = e.getKey();
			String path = id.getPath();
			String base = path.substring(DIR.length() + 1, path.length() - ".json".length());
			String name = QuadaAdvancedText.MOD_ID.equals(id.getNamespace()) ? base : id.getNamespace() + ":" + base;
			try (Reader r = e.getValue().openAsReader()) {
				loaded.put(name, parse(name, JsonParser.parseReader(r).getAsJsonObject()));
			} catch (Exception ex) {
				failed++;
				QuadaAdvancedText.LOG.warn("effect file {} ({}) skipped: {}", id, e.getValue().sourcePackId(), ex.getMessage());
			}
		}
		QatEffects.reload(loaded);
		QuadaAdvancedText.LOG.info("QuadaAdvancedText effects — {} from resource packs ({} failed) · {} total",
			loaded.size(), failed, QatEffects.size());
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
}
