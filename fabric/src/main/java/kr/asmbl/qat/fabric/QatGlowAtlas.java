package kr.asmbl.qat.fabric;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import kr.asmbl.qat.fabric.mixin.BakedSheetGlyphAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 후광 그림 — 글자마다 «글자 가장자리에서 얼마나 떨어졌나» 로 옅어지는 번짐을 미리 구워 우리 텍스처에 둔다.
 * <p>
 * 글자 사본을 여러 장 겹치는 방식은 못 쓴다: 바닐라 글 셰이더가 알파 0.1 미만 화소를 버려서 옅은 겹을 쌓을 수 없고,
 * 겹 수가 적으면 사본이 줄무늬로 보인다. 구운 그림 한 장이면 사각형 하나로 매끈하다(렌더 타입은 바닐라 글 것 그대로 — Iris 경로가 같다).
 * <p>
 * 글자 화소는 글꼴 아틀라스(GPU)를 한 번 읽어 와서 얻는다 — 비트맵 · 유니폰트 · 트루타입을 가리지 않는다.
 * 읽기는 몇 프레임 늦게 끝나므로 그동안 그 글자의 후광은 안 그려진다.
 * 렌더 스레드에서만 쓴다.
 */
public final class QatGlowAtlas {

	/** 후광 그림 해상도(도트당 화소) — GUI 는 가까운 화소 고르기라 GUI 배율(2 ~ 4)만큼은 있어야 계단이 안 보인다 */
	private static final int DENSITY = 4;
	private static final int PAGE = 1024;
	private static final int MAX_PAGES = 6;
	private static final int MAX_ENTRY = 192;
	/** 한 프레임에 굽는 수 — 새 글이 한꺼번에 떠도 멈칫하지 않게 */
	private static final int BUILD_BUDGET = 24;
	/** 글자 바로 곁의 알파 */
	private static final float CORE = 0.9f;
	private static final float FONT_ATLAS = 256f;

	private static final Map<GpuTexture, Snapshot> SNAPSHOTS = new IdentityHashMap<>();
	private static final Map<Key, Entry> ENTRIES = new HashMap<>();
	private static final List<Page> PAGES = new ArrayList<>();
	/** 글꼴 아틀라스에 글자가 더해질 때마다 오른다 */
	private static int fontVersion;
	private static boolean resetPending;
	private static long budgetFrame = -1;
	private static int budgetLeft;

	private QatGlowAtlas() {
	}

	/** 글꼴 아틀라스에 글자가 새로 올라갔다(FontTexture.add) */
	public static void fontChanged() {
		fontVersion++;
	}

	/** 글꼴 아틀라스가 닫혔다(리소스 리로드) — 다음 요청 때 통째로 비운다 */
	public static void invalidateAll() {
		resetPending = true;
	}

	/** 구운 후광 하나 — ready 가 아니면 아직 그릴 수 없다 */
	public static final class Entry {
		public boolean ready;
		/** 후광 사각형 — 글자 사각형의 (left, up) 에서 잰 도트 */
		public float x0, y0, x1, y1;
		public float u0, v0, u1, v1;
		public GlyphRenderTypes renderTypes;
		public GpuTextureView view;
		private boolean failed;
		private int needVersion;
		private Key key;
		private BakedSheetGlyphAccessor glyph;
	}

	private record Key(GpuTexture texture, int tx0, int ty0, int tx1, int ty1, int r16, int soft16) {
	}

	private static final class Snapshot {
		byte[] alpha;
		int width;
		int height;
		/** 읽기를 낸 시점의 fontVersion(−1 = 아직 없음) */
		int version = -1;
		boolean pending;
	}

	private static final class Page {
		Identifier id;
		GpuTexture texture;
		GpuTextureView view;
		TextureResources resources;
		GlyphRenderTypes renderTypes;
		int shelfX;
		int shelfY;
		int shelfH;
	}

	/**
	 * 이 글자 · 반경의 후광을 찾는다(없으면 만들기 시작한다) — 글을 준비할 때(바닐라가 글자를 굽는 때와 같은 때) 부른다.
	 * @return 글리프가 후광을 낼 수 없으면 null
	 */
	public static Entry request(BakedSheetGlyphAccessor g, GpuTextureView fontView, float r, float soft) {
		long t0 = QatPerf.start();
		Entry e = find(g, fontView, r, soft);
		QatPerf.glowPrep(t0, true);
		return e;
	}

	private static Entry find(BakedSheetGlyphAccessor g, GpuTextureView fontView, float r, float soft) {
		if (resetPending) {
			reset();
		}
		if (fontView == null || fontView.isClosed() || r <= 0f) {
			return null;
		}
		GpuTexture tex = fontView.texture();
		int w = tex.getWidth(0);
		int h = tex.getHeight(0);
		int tx0 = Math.round(g.qat$u0() * w);
		int tx1 = Math.round(g.qat$u1() * w);
		int ty0 = Math.round(g.qat$v0() * h);
		int ty1 = Math.round(g.qat$v1() * h);
		if (tx1 <= tx0 || ty1 <= ty0) {
			return null;
		}
		Key key = new Key(tex, tx0, ty0, tx1, ty1, Math.round(r * 16), Math.round(soft * 16));
		Entry e = ENTRIES.get(key);
		if (e == null) {
			e = new Entry();
			e.needVersion = fontVersion;
			e.key = key;
			e.glyph = g;
			ENTRIES.put(key, e);
		}
		step(e);
		return e;
	}

	/** 아직 안 구워진 후광을 한 걸음 나아가게 한다 — 아틀라스 읽기를 내거나 · 읽기가 끝났으면 굽는다 */
	public static void advance(Entry e) {
		long t0 = QatPerf.start();
		step(e);
		QatPerf.glowPrep(t0, false);
	}

	private static void step(Entry e) {
		if (e.ready || e.failed || resetPending) {
			return;
		}
		GpuTexture tex = e.key.texture;
		if (tex.isClosed()) {
			e.failed = true;
			return;
		}
		Snapshot s = SNAPSHOTS.computeIfAbsent(tex, k -> new Snapshot());
		if (s.version < e.needVersion) {
			if (!s.pending) {
				readBack(tex, s);
				QatPerf.glowReadback();
			}
			return;
		}
		if (takeBudget()) {
			try {
				build(e, e.key, s, e.glyph);
			} catch (RuntimeException ex) {
				e.failed = true;
				QuadaAdvancedText.LOG.warn("glow bake failed", ex);
			}
		}
	}

	private static boolean takeBudget() {
		long frame = QatClock.frame(QatClock.seconds());
		if (frame != budgetFrame) {
			budgetFrame = frame;
			budgetLeft = BUILD_BUDGET;
		}
		return budgetLeft-- > 0;
	}

	/** 글꼴 아틀라스를 통째로 읽어 온다 — 256 × 256 이라 가볍다 · 끝나는 것은 GPU 가 마친 뒤(몇 프레임) */
	private static void readBack(GpuTexture tex, Snapshot s) {
		int w = tex.getWidth(0);
		int h = tex.getHeight(0);
		int block = tex.getFormat().blockSize();
		if ((tex.usage() & GpuTexture.USAGE_COPY_SRC) == 0) {
			s.version = Integer.MAX_VALUE;
			s.alpha = null;
			return;
		}
		GpuBuffer buf = RenderSystem.getDevice().createBuffer(() -> "qat glow readback",
			GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) w * h * block);
		RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(tex, buf, 0L, 0);
		s.pending = true;
		int version = fontVersion;
		RenderSystem.queueFencedTask(() -> {
			try (GpuBufferSlice.MappedView view = buf.map(true, false)) {
				ByteBuffer d = view.data();
				byte[] a = new byte[w * h];
				// 색 아틀라스(RGBA)는 알파 · 회색 아틀라스(R8)는 그 한 칸
				int at = block >= 4 ? 3 : 0;
				for (int i = 0; i < a.length; i++) {
					a[i] = d.get(i * block + at);
				}
				s.alpha = a;
				s.width = w;
				s.height = h;
				s.version = version;
			} catch (RuntimeException ex) {
				s.version = Integer.MAX_VALUE;
				s.alpha = null;
				QuadaAdvancedText.LOG.warn("glow readback failed", ex);
			} finally {
				s.pending = false;
				buf.close();
			}
		});
	}

	private static void build(Entry e, Key key, Snapshot s, BakedSheetGlyphAccessor g) {
		if (s.alpha == null) {
			e.failed = true;
			return;
		}
		int tw = key.tx1 - key.tx0;
		int th = key.ty1 - key.ty0;
		float gw = g.qat$right() - g.qat$left();
		float gh = g.qat$down() - g.qat$up();
		if (gw <= 0f || gh <= 0f) {
			e.failed = true;
			return;
		}
		// 글자 화소 1칸의 도트 크기
		float sx = gw / tw;
		float sy = gh / th;
		// 찬 화소 목록(도트 좌표의 사각형)
		float[] bx = new float[tw * th];
		float[] by = new float[tw * th];
		int n = 0;
		for (int y = 0; y < th; y++) {
			for (int x = 0; x < tw; x++) {
				int ax = key.tx0 + x;
				int ay = key.ty0 + y;
				if (ax < s.width && ay < s.height && (s.alpha[ay * s.width + ax] & 0xFF) >= 128) {
					bx[n] = x * sx;
					by[n] = y * sy;
					n++;
				}
			}
		}
		float r = key.r16 / 16f;
		float soft = key.soft16 / 16f;
		int density = DENSITY;
		while (density > 1 && (Math.ceil((gw + 2 * r) * density) + 2 > MAX_ENTRY || Math.ceil((gh + 2 * r) * density) + 2 > MAX_ENTRY)) {
			density--;
		}
		// 가장자리에 빈 화소 한 줄 — 부드럽게 고르는(LINEAR) 표본이 이웃 그림을 끌어오지 않는다
		float pad = r + 1f / density;
		int ow = (int) Math.ceil((gw + 2 * pad) * density);
		int oh = (int) Math.ceil((gh + 2 * pad) * density);
		if (n == 0 || ow > PAGE || oh > PAGE) {
			e.failed = true;
			return;
		}
		// 부드러움 0 ~ 1 → 옅어지는 굽이(1 = 곧게 · 3 = 가장자리로 길게 끌림)
		double power = 1 + 2 * soft;
		ByteBuffer out = MemoryUtil.memAlloc(ow * oh * 4);
		try {
			for (int py = 0; py < oh; py++) {
				float y = (py + 0.5f) / density - pad;
				for (int px = 0; px < ow; px++) {
					float x = (px + 0.5f) / density - pad;
					float best = r * r;
					for (int i = 0; i < n; i++) {
						float dx = x < bx[i] ? bx[i] - x : Math.max(0f, x - (bx[i] + sx));
						float dy = y < by[i] ? by[i] - y : Math.max(0f, y - (by[i] + sy));
						float d2 = dx * dx + dy * dy;
						if (d2 < best) {
							best = d2;
							if (d2 == 0f) {
								break;
							}
						}
					}
					float d = (float) Math.sqrt(best);
					int a = d >= r ? 0 : Math.round(255 * CORE * (float) Math.pow(1 - d / r, power));
					out.putInt(0x00FFFFFF | (a << 24));
				}
			}
			out.flip();
			Page page = place(ow, oh);
			if (page == null) {
				e.failed = true;
				return;
			}
			int ox = page.shelfX - ow - 1;
			int oy = page.shelfY;
			RenderSystem.getDevice().createCommandEncoder().writeToTexture(page.texture, out, 0, 0, ox, oy, ow, oh);
			// 사각형 · UV 모두 반 화소 안쪽(화소 중심에서 중심까지)
			float half = 0.5f / density;
			e.x0 = -pad + half;
			e.y0 = -pad + half;
			e.x1 = -pad + (float) ow / density - half;
			e.y1 = -pad + (float) oh / density - half;
			e.u0 = (ox + 0.5f) / PAGE;
			e.v0 = (oy + 0.5f) / PAGE;
			e.u1 = (ox + ow - 0.5f) / PAGE;
			e.v1 = (oy + oh - 0.5f) / PAGE;
			e.renderTypes = page.renderTypes;
			e.view = page.view;
			e.ready = true;
			QatPerf.glowBaked();
		} finally {
			MemoryUtil.memFree(out);
		}
	}

	/** 선반 채우기 — 자리를 잡고 그 쪽을 돌려준다(shelfX 는 이미 다음 칸으로 가 있다) */
	private static Page place(int w, int h) {
		Page p = PAGES.isEmpty() ? null : PAGES.get(PAGES.size() - 1);
		if (p != null && p.shelfX + w + 1 > PAGE) {
			p.shelfY += p.shelfH + 1;
			p.shelfX = 0;
			p.shelfH = 0;
		}
		if (p == null || p.shelfY + h > PAGE) {
			if (PAGES.size() >= MAX_PAGES) {
				// 다 찼다 — 통째로 비우고 다시 굽는다(이번 것은 다음 요청 때)
				resetPending = true;
				return null;
			}
			p = newPage(PAGES.size());
			PAGES.add(p);
		}
		p.shelfX += w + 1;
		p.shelfH = Math.max(p.shelfH, h);
		return p;
	}

	private static Page newPage(int index) {
		Page p = new Page();
		p.id = Identifier.fromNamespaceAndPath(QuadaAdvancedText.MOD_ID, "glow/" + index);
		p.texture = RenderSystem.getDevice().createTexture(() -> "qat glow " + index,
			GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, PAGE, PAGE, 1, 1);
		p.view = RenderSystem.getDevice().createTextureView(p.texture);
		p.resources = new TextureResources(p.texture, p.view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		Minecraft.getInstance().getTextureManager().registerProvider(p.id, new ExternalTextureProvider(p.resources));
		// 바닐라 글 렌더 타입 그대로 — «향상된 투명도»(바닐라 OIT)를 켜면 후광도 같이 탄다
		p.renderTypes = GlyphRenderTypes.createForColorTexture(p.id);
		return p;
	}

	private static void reset() {
		resetPending = false;
		for (Page p : PAGES) {
			Minecraft.getInstance().getTextureManager().release(p.id);
			p.resources.close();
		}
		PAGES.clear();
		ENTRIES.clear();
		SNAPSHOTS.clear();
	}
}
