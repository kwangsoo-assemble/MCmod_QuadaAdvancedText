package kr.asmbl.qat.fabric;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * 설정 — config/quada_advanced_text.json · Mod Menu 화면(plan 3-9).
 * mode 를 바꾸면 명세 캐시가 비워진다(generation) — 다음 프레임부터 바로 먹는다.
 */
public final class QatConfig {

	public enum Mode {
		/** 모든 효과 */
		ALL,
		/** 움직임(효과 · 띠 효과)을 끄고 색 · 그림자 축 · 크기 · 자리만 */
		COLOR_ONLY,
		/** 바닐라와 같다 — 표지판 테두리 고침도 끈다 */
		OFF;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public static final int GLOW_RADIUS_MAX = 6;

	public static volatile Mode mode = Mode.ALL;
	/** 후광 반경 상한(도트) — 넓은 후광이 비쌀 때 줄인다 */
	public static volatile int glowMaxRadius = GLOW_RADIUS_MAX;
	/** 빛나는 표지판 한글 테두리 틈 고침(M86) */
	public static volatile boolean signGlowFix = true;
	/** 글 안 스프라이트(object 컴포넌트)는 shadow_color · shadow_type 을 안 정하면 그림자 없음 */
	public static volatile boolean spriteShadowOff = true;
	/** 리소스팩 qat_sprites 가 고른 글 스프라이트는 8 × 8 이 아니라 그림 크기 그대로(QatSpriteSize) */
	public static volatile boolean spriteSize = true;
	/** 모르는 효과 · 그림자 · 염색 이름을 로그에 한 번씩 */
	public static volatile boolean logUnknown = true;

	private static volatile int generation = 1;

	private QatConfig() {
	}

	public static int generation() {
		return generation;
	}

	public static boolean signGlowFixOn() {
		return signGlowFix && mode != Mode.OFF;
	}

	public static boolean spriteShadowOffOn() {
		return spriteShadowOff && mode != Mode.OFF;
	}

	public static boolean spriteSizeOn() {
		return spriteSize && mode != Mode.OFF;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("quada_advanced_text.json");
	}

	public static void load() {
		Path p = path();
		if (!Files.exists(p)) {
			save();
			return;
		}
		try {
			JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
			if (o.has("mode")) {
				String m = o.get("mode").getAsString().trim().toUpperCase(Locale.ROOT);
				for (Mode v : Mode.values()) {
					if (v.name().equals(m)) {
						mode = v;
					}
				}
			}
			if (o.has("glowMaxRadius")) {
				glowMaxRadius = Math.max(0, Math.min(GLOW_RADIUS_MAX, o.get("glowMaxRadius").getAsInt()));
			}
			if (o.has("signGlowFix")) {
				signGlowFix = o.get("signGlowFix").getAsBoolean();
			}
			if (o.has("spriteShadowOff")) {
				spriteShadowOff = o.get("spriteShadowOff").getAsBoolean();
			}
			if (o.has("spriteSize")) {
				spriteSize = o.get("spriteSize").getAsBoolean();
			}
			if (o.has("logUnknown")) {
				logUnknown = o.get("logUnknown").getAsBoolean();
			}
		} catch (Exception e) {
			QuadaAdvancedText.LOG.warn("config read failed — defaults: {}", e.toString());
		}
		generation++;
	}

	/** 화면에서 값을 바꾼 뒤 — 저장하고 캐시를 비운다 */
	public static void changed() {
		generation++;
		QatSpriteSize.clear();
		save();
	}

	private static void save() {
		JsonObject o = new JsonObject();
		o.addProperty("mode", mode.key());
		o.addProperty("glowMaxRadius", glowMaxRadius);
		o.addProperty("signGlowFix", signGlowFix);
		o.addProperty("spriteShadowOff", spriteShadowOff);
		o.addProperty("spriteSize", spriteSize);
		o.addProperty("logUnknown", logUnknown);
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(o), StandardCharsets.UTF_8);
		} catch (IOException e) {
			QuadaAdvancedText.LOG.warn("config write failed: {}", e.toString());
		}
	}
}
