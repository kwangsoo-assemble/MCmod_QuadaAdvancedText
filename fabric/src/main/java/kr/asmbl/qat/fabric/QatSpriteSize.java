package kr.asmbl.qat.fabric;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.platform.NativeImage;
import kr.asmbl.qat.fabric.mixin.SpriteContentsAccessor;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 글 스프라이트 크기 — 리소스팩 assets/&lt;ns&gt;/qat_sprites/&lt;이름&gt;.json 이 고른 스프라이트를 비트맵 폰트처럼 그린다.
 * {"sprites": {"icon/kbm/": {"height": 12, "ascent": 9}, "icon/emoji/bell": {"height": 10, "ascent": 8}}}
 * 키는 그 네임스페이스 안 스프라이트 경로 · 접두사도 되고 긴 것이 이긴다 · height 를 빼면 그림 높이 · ascent 를 빼면 height(바닥이 기준선).
 * 셈은 바닐라 비트맵 폰트와 같다 — 배율 = height ÷ 그림 높이 · 그리는 폭 = 그림 폭 × 배율 · 윗선 = 글 y + 7 - ascent ·
 * 전진폭 = 불투명한 오른쪽 끝 열 × 배율(반올림) + 1. 움직이는 스프라이트(.png.mcmeta)는 프레임 한 칸이 그림이다.
 * 고르지 않은 스프라이트는 바닐라 그대로 8 × 8.
 */
public final class QatSpriteSize implements ResourceManagerReloadListener {

	public static final QatSpriteSize INSTANCE = new QatSpriteSize();
	private static final String DIR = "qat_sprites";

	/** 한 스프라이트의 크기 — 그리는 폭 · 높이 · 윗선(칸) · 전진폭 */
	public record Size(float w, float h, float ascent, GlyphInfo info) {
	}

	/** height · ascent 가 NaN 이면 적지 않은 것 */
	private record Rule(String ns, String prefix, float height, float ascent) {
	}

	private static final Size VANILLA = new Size(8f, 8f, 8f, null);

	private static volatile List<Rule> rules = List.of();
	/** 스프라이트 객체마다 한 번 셈 — 아틀라스를 다시 짜면 객체가 바뀌어 새로 센다 */
	private static final Map<TextureAtlasSprite, Size> CACHE = new ConcurrentHashMap<>();

	private QatSpriteSize() {
	}

	/** 이 스프라이트를 고른 크기로 그리면 그 크기 · 아니면 null(바닐라 8 × 8) */
	public static Size of(TextureAtlasSprite sprite) {
		if (!QatConfig.spriteSizeOn() || rules.isEmpty()) {
			return null;
		}
		Size s = CACHE.computeIfAbsent(sprite, QatSpriteSize::measure);
		return s == VANILLA ? null : s;
	}

	private static Size measure(TextureAtlasSprite sprite) {
		SpriteContents c = sprite.contents();
		Identifier id = c.name();
		Rule best = null;
		for (Rule r : rules) {
			if (r.ns.equals(id.getNamespace()) && id.getPath().startsWith(r.prefix)
				&& (best == null || r.prefix.length() > best.prefix.length())) {
				best = r;
			}
		}
		if (best == null) {
			return VANILLA;
		}
		int fw = c.width();
		int fh = c.height();
		float h = Float.isNaN(best.height) ? fh : best.height;
		float scale = h / fh;
		float ascent = Float.isNaN(best.ascent) ? h : best.ascent;
		int advance = (int) (0.5 + opaqueWidth(c, fw) * scale) + 1;
		return new Size(fw * scale, h, ascent, GlyphInfo.simple(advance));
	}

	/** 불투명 픽셀이 있는 오른쪽 끝 열 + 1 — 모든 프레임을 겹쳐 본다(프레임마다 폭이 달라도 전진폭은 하나) · 못 읽으면 프레임 폭 */
	private static int opaqueWidth(SpriteContents c, int fw) {
		try {
			NativeImage img = ((SpriteContentsAccessor) c).qat$originalImage();
			if (img == null || img.isClosed()) {
				return fw;
			}
			int right = 0;
			for (int y = 0; y < img.getHeight(); y++) {
				for (int x = img.getWidth() - 1; x >= 0; x--) {
					int col = x % fw + 1;
					if (col <= right) {
						continue;
					}
					if (((img.getPixel(x, y) >>> 24) & 0xFF) != 0) {
						right = col;
					}
				}
			}
			return right == 0 ? fw : right;
		} catch (RuntimeException ex) {
			return fw;
		}
	}

	@Override
	public String getName() {
		return "QuadaAdvancedText sprite sizes";
	}

	@Override
	public void onResourceManagerReload(ResourceManager rm) {
		List<Rule> next = new ArrayList<>();
		int failed = 0;
		for (Map.Entry<Identifier, Resource> e : rm.listResources(DIR, id -> id.getPath().endsWith(".json")).entrySet()) {
			Identifier id = e.getKey();
			try (Reader r = e.getValue().openAsReader()) {
				JsonObject o = JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("sprites");
				for (Map.Entry<String, JsonElement> p : o.entrySet()) {
					JsonObject v = p.getValue().getAsJsonObject();
					float height = v.has("height") ? v.get("height").getAsFloat() : Float.NaN;
					float ascent = v.has("ascent") ? v.get("ascent").getAsFloat() : Float.NaN;
					if (!Float.isNaN(height) && height <= 0f) {
						throw new IllegalArgumentException("height must be > 0 at «" + p.getKey() + "»");
					}
					next.add(new Rule(id.getNamespace(), p.getKey(), height, ascent));
				}
			} catch (Exception ex) {
				failed++;
				QuadaAdvancedText.LOG.warn("sprite size file {} ({}) skipped: {}", id, e.getValue().sourcePackId(), ex.getMessage());
			}
		}
		rules = List.copyOf(next);
		CACHE.clear();
		QuadaAdvancedText.LOG.info("QuadaAdvancedText sprite sizes — {} entries ({} failed)", next.size(), failed);
	}

	/** 설정을 바꾸면 셈을 버린다 */
	public static void clear() {
		CACHE.clear();
	}
}
