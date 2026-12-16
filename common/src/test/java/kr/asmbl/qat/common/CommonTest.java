package kr.asmbl.qat.common;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CommonTest {

	// ── 명세 ──

	@Test
	void shadowGiven() {
		assertTrue(QatSpecCodec.parse("qat:shadow_type=vanilla").shadowGiven());
		assertTrue(QatSpecCodec.parse("qat:shadow_type=none").shadowGiven());
		assertTrue(QatSpecCodec.parse("qat:effect=wave;shadow_type=outline c=#000000").shadowGiven());
		assertFalse(QatSpecCodec.parse("qat:effect=wave").shadowGiven());
		assertFalse(QatSpecCodec.parse("qat:dye=rainbow").shadowGiven());
	}

	@Test
	void notQat() {
		assertNull(QatSpecCodec.parse("hello"));
		assertNull(QatSpecCodec.parse(null));
		assertEquals("hello", QatSpecCodec.original("hello"));
	}

	@Test
	void parseAxes() {
		QatSpec s = QatSpecCodec.parse("qat:effect=wave a=2 f=1;effect=fade;shadow_type=outline w=1 c=#000000;dye=gradient colors=#FF0000,#00FF00 angle=45;scale=2;offset=-3|/say hi");
		assertNotNull(s);
		assertEquals(2, s.effects.size());
		assertEquals("wave", s.effects.get(0).name());
		assertEquals(2.0, s.effects.get(0).num("a", 0));
		assertEquals("outline", s.shadow.name());
		assertEquals("#000000", s.shadow.str("c", null));
		assertEquals("#FF0000,#00FF00", s.dye.str("colors", null));
		assertEquals(2f, s.scale);
		assertEquals(-3f, s.offset);
		assertEquals("/say hi", s.original);
		assertTrue(s.changesWidth());
	}

	@Test
	void quotedValues() {
		QatSpec s = QatSpecCodec.parse("qat:effect=expr dy='sin(t*6 + i*0.5) * 2' rot='a;b=c|d'");
		assertEquals("sin(t*6 + i*0.5) * 2", s.effects.get(0).str("dy", null));
		// 따옴표 안의 | 는 원래 삽입 글 구분이 아니다
		assertNull(s.original);
		assertEquals("a;b=c|d", s.effects.get(0).str("rot", null));
	}

	@Test
	void originalOnly() {
		assertEquals("/say 안녕", QatSpecCodec.original("qat:effect=wave|/say 안녕"));
		assertNull(QatSpecCodec.original("qat:effect=wave"));
		assertNull(QatSpecCodec.original("qat:effect=wave|"));
	}

	@Test
	void roundTrip() {
		String in = "qat:effect=wave a=2;effect=expr dy='sin(t) * 2';shadow_type=thin_outline;dye=rainbow;scale=1.5;offset=-3|orig";
		QatSpec s = QatSpecCodec.parse(in);
		assertEquals(s, QatSpecCodec.parse(QatSpecCodec.encode(s)));
		assertEquals(in, QatSpecCodec.encode(s));
	}

	@Test
	void brokenItemsAreSkipped() {
		QatSpec s = QatSpecCodec.parse("qat:;;effect=;nonsense;scale=abc;unknown=1;effect=wave");
		assertEquals(1, s.effects.size());
		assertTrue(Float.isNaN(s.scale));
	}

	@Test
	void mergeInnerWins() {
		QatSpec outer = QatSpecCodec.parse("qat:effect=wave;dye=rainbow;scale=2|outer");
		QatSpec inner = QatSpecCodec.parse("qat:effect=fade;dye=metal");
		QatSpec m = outer.merge(inner);
		assertEquals(2, m.effects.size());
		assertEquals("wave", m.effects.get(0).name());
		assertEquals("metal", m.dye.name());
		assertEquals(2f, m.scale);
		assertEquals("outer", m.original);
	}

	// ── 식 ──

	private static double ev(String src, double t, int i) throws Exception {
		QatExpr e = QatExpr.compile(src, Map.of("a", QatExpr.FIXED));
		double[] v = new double[QatExpr.FIXED + 1];
		v[QatExpr.T] = t;
		v[QatExpr.I] = i;
		v[QatExpr.FIXED] = 3;
		return e.eval(v);
	}

	@Test
	void exprBasics() throws Exception {
		assertEquals(7, ev("1 + 2 * 3", 0, 0), 1e-9);
		assertEquals(9, ev("(1 + 2) * a", 0, 0), 1e-9);
		assertEquals(-8, ev("-2^3", 0, 0), 1e-9);
		assertEquals(512, ev("2^3^2", 0, 0), 1e-9);
		assertEquals(1, ev("t > 1 && i == 2", 2, 2), 1e-9);
		assertEquals(5, ev("i < 1 ? 4 : 5", 0, 3), 1e-9);
		assertEquals(Math.sin(2), ev("sin(t)", 2, 0), 1e-9);
		assertEquals(0.5, ev("clamp(0.5, 0, 1)", 0, 0), 1e-9);
		assertEquals(1, ev("mod(-1, 2)", 0, 0), 1e-9);
		assertEquals(0, ev("1 / 0", 0, 0), 1e-9);
		assertEquals(1e3, ev("1e3", 0, 0), 1e-9);
	}

	@Test
	void exprErrors() {
		assertThrows(QatExpr.ParseException.class, () -> QatExpr.compile("sin(", Map.of()));
		assertThrows(QatExpr.ParseException.class, () -> QatExpr.compile("foo + 1", Map.of()));
		assertThrows(QatExpr.ParseException.class, () -> QatExpr.compile("sin(1, 2)", Map.of()));
		assertThrows(QatExpr.ParseException.class, () -> QatExpr.compile("1 2", Map.of()));
	}

	@Test
	void rndIsNotFolded() throws Exception {
		QatExpr e = QatExpr.compile("rnd(1) * 2", Map.of());
		double[] v = new double[QatExpr.FIXED];
		double a = e.eval(v);
		v[QatExpr.FRAME] = 1;
		double b = e.eval(v);
		assertNotEquals(a, b);
		// 같은 프레임 · 같은 글자면 같은 값(본문 · 그림자 패스가 어긋나지 않는다)
		assertEquals(b, e.eval(v));
	}

	@Test
	void longUptimeStaysSmooth() throws Exception {
		// 일주일 켠 뒤의 시간 — float 로 곱하면 계단지는 자리(13절 함정 3)
		double week = 7 * 24 * 3600.0;
		QatExpr e = QatExpr.compile("sin(t * 6.25)", Map.of());
		double[] v = new double[QatExpr.FIXED];
		v[QatExpr.T] = week;
		double a = e.eval(v);
		v[QatExpr.T] = week + 0.016;
		double b = e.eval(v);
		assertNotEquals(a, b);
		assertTrue(Math.abs(a - b) < 0.2);
	}

	// ── 효과 정의 ──

	@Test
	void effectDefBindAndApply() throws Exception {
		Map<String, Double> p = new LinkedHashMap<>();
		p.put("a", 1.0);
		p.put("f", 6.25);
		QatEffectDef d = QatEffectDef.compile("wave", p, Map.of("dy", "sin(x * 0.1 - t * f) * a"), 2);
		QatTransform tr = new QatTransform();
		d.bind(QatSpecCodec.parse("qat:effect=wave a=3").effects.get(0)).apply(1.0, 0, 0, 'A', 0, tr);
		assertEquals((float) (Math.sin(-6.25) * 3), tr.dy, 1e-5);
		assertThrows(QatExpr.ParseException.class, () -> QatEffectDef.compile("x", p, Map.of(), 0));
	}

	@Test
	void skewPivotAndHeight() {
		QatEffectDef d = QatBuiltins.compileAll((n, m) -> fail(n + ": " + m)).get("skew");
		QatTransform base = new QatTransform();
		d.bind(QatSpecCodec.parse("qat:effect=skew").effects.get(0)).apply(0.3, 0, 0, 'A', 0, base);
		assertEquals(1f, base.sy, 1e-6);
		assertEquals(4f, base.pivotY, 1e-6);
		assertEquals((float) Math.sin(Math.PI * 2 * 0.3 * 1.33), base.shear, 1e-5);
		// 1.21.8 꼴 — 세로 크기 0.556(t=0) · 0.769(¼주기) · 1.25(½주기) · 축은 아래끝 8
		QatEffectDef.Bound old = d.bind(QatSpecCodec.parse("qat:effect=skew f=0.667 y=8 smin=0.556 smax=1.25 sf=1.33").effects.get(0));
		double[] at = {0, 0.25 / 1.33, 0.5 / 1.33};
		double[] want = {0.556, 0.769, 1.25};
		for (int k = 0; k < at.length; k++) {
			QatTransform tr = new QatTransform();
			old.apply(at[k], 0, 0, 'A', 0, tr);
			assertEquals(want[k], tr.sy, 0.01);
			assertEquals(8f, tr.pivotY, 1e-6);
		}
	}

	@Test
	void inlineExpr() throws Exception {
		QatSpec s = QatSpecCodec.parse("qat:effect=expr dy='a * 2' a=4 margin=8");
		QatEffectDef d = QatEffectDef.inline(s.effects.get(0));
		QatTransform tr = new QatTransform();
		d.bind(s.effects.get(0)).apply(0, 0, 0, 0, 0, tr);
		assertEquals(8f, tr.dy);
		assertEquals(8f, d.margin);
	}

	@Test
	void transformComposes() {
		QatTransform tr = new QatTransform();
		tr.add(1, 2);
		tr.add(1, 3);
		tr.add(3, 2);
		tr.add(3, 0.5);
		tr.add(6, 5);
		assertEquals(5f, tr.dy);
		assertEquals(1f, tr.sx);
		assertEquals(1f, tr.alpha);
	}

	@Test
	void builtinsCompileAndMove() {
		StringBuilder err = new StringBuilder();
		Map<String, QatEffectDef> all = QatBuiltins.compileAll((n, m) -> err.append(n).append(": ").append(m).append('\n'));
		assertEquals("", err.toString());
		assertEquals(15, all.size());
		// 효과마다 시간에 따라 무언가 바뀐다
		for (Map.Entry<String, QatEffectDef> e : all.entrySet()) {
			QatEffectDef.Bound b = e.getValue().bind(null);
			boolean moved = false;
			QatTransform first = new QatTransform();
			b.apply(0.1, 2, 12, 'A', 2, first);
			for (int k = 1; k < 40 && !moved; k++) {
				QatTransform tr = new QatTransform();
				double t = 0.1 + k * 0.037;
				b.apply(t, 2, 12, 'A', (long) Math.floor(t * 20), tr);
				moved = tr.dx != first.dx || tr.dy != first.dy || tr.rot != first.rot || tr.sx != first.sx
					|| tr.sy != first.sy || tr.shear != first.shear || tr.alpha != first.alpha || tr.bright != first.bright;
			}
			assertTrue(moved, e.getKey() + " 가 움직이지 않는다");
		}
	}

	// ── 코드 효과(띠) ──

	@Test
	void codeEffectsMoveBands() {
		for (QatCodeEffect.Def d : QatCodeEffect.BUILTINS.values()) {
			QatCodeEffect.Bound b = d.bind(QatSpec.Item.of(d.name()));
			if (b.reveals()) {
				continue;   // 타자기 · 난독화 풀기는 띠가 아니라 글자를 숨기거나 바꾼다 — RevealTest
			}
			boolean changed = false;
			for (int k = 0; k < 400 && !changed; k++) {
				double t = 0.05 + k * 0.137;
				QatTransform tr = new QatTransform();
				QatBands bands = new QatBands();
				bands.reset(8);
				b.apply(t, 3, 20, tr, bands);
				changed = !tr.isIdentity() || bands.chroma > 0 || (bands.warp && bands.warpA != 0) || bands.grid;
				for (int r = 0; r < bands.rows && !changed; r++) {
					changed = bands.dx[r] != 0 || bands.bright[r] != 1f;
				}
			}
			assertTrue(changed, d.name() + " 가 아무것도 안 바꾼다");
			assertTrue(b.margin() >= 0 && b.margin() <= 64, d.name() + " margin");
		}
	}

	@Test
	void shadowSpecParses() {
		QatShadowSpec o = QatShadowSpec.of(new QatSpec.Item("outline", java.util.Map.of("w", "2", "c", "#112233")));
		assertEquals(QatShadowSpec.Kind.OUTLINE, o.kind);
		assertEquals(2f, o.w);
		assertTrue(o.hasColor);
		assertEquals(0xFF112233, o.color);
		QatShadowSpec thin = QatShadowSpec.of(QatSpec.Item.of("thin_outline"));
		assertEquals(0.5f, thin.w, 1e-6);
		assertTrue(!thin.hasColor);
		QatShadowSpec g = QatShadowSpec.of(new QatSpec.Item("glow", java.util.Map.of("r", "99", "c", "80FF0000")));
		assertEquals((float) QatShadowSpec.GLOW_MAX_RADIUS, g.r);
		assertEquals(0x80FF0000, g.color);
		assertEquals(null, QatShadowSpec.of(QatSpec.Item.of("nope")));
		assertEquals(QatShadowSpec.Kind.SIGN_GLOW, QatShadowSpec.of(QatSpec.Item.of("sign_glow")).kind);
	}

	@Test
	void codeEffectParamsOverride() {
		QatCodeEffect.Def g = QatCodeEffect.BUILTINS.get("glitch");
		QatCodeEffect.Bound always = g.bind(new QatSpec.Item("glitch", java.util.Map.of("p", "1", "py", "0", "offset", "3")));
		QatTransform tr = new QatTransform();
		QatBands bands = new QatBands();
		bands.reset(8);
		always.apply(1.234, 0, 0, tr, bands);
		assertTrue(Math.abs(tr.dx) <= 3f);
		QatCodeEffect.Bound none = g.bind(new QatSpec.Item("glitch", java.util.Map.of("p", "0", "py", "0")));
		tr.reset();
		none.apply(1.234, 0, 0, tr, bands);
		assertTrue(tr.isIdentity());
		// 같은 걸음 · 같은 글자는 같은 값(본문 · 그림자 · 잔상이 어긋나지 않게)
		QatTransform a1 = new QatTransform();
		QatTransform a2 = new QatTransform();
		always.apply(5.0, 7, 0, a1, bands);
		always.apply(5.0 + 0.01, 7, 0, a2, bands);
		assertEquals(a1.dx, a2.dx);
	}

	// ── 레거시 ──

	@Test
	void legacySection() {
		assertEquals("<reset><!italic><green>초록 <bold>굵게", QatLegacy.toTags("§a초록 §l굵게", false));
		assertEquals("<reset><!italic><#FF8800>주황", QatLegacy.toTags("§x§F§F§8§8§0§0주황", false));
		assertEquals("plain", QatLegacy.toTags("plain", false));
		assertEquals("R&D", QatLegacy.toTags("R&D", false));
	}

	@Test
	void legacyAmpersand() {
		assertEquals("<reset><!italic><green>a", QatLegacy.toTags("&aa", true));
		assertEquals("<reset><!italic><#12ABEF>x", QatLegacy.toTags("&#12ABEFx", true));
		assertEquals("<reset><!italic><#FF8800>x", QatLegacy.toTags("&x&F&F&8&8&0&0x", true));
		// &b 는 하늘색 코드다 — 코드가 아닌 글자만 글 그대로 남는다
		assertEquals("A&Z", QatLegacy.toTags("A&Z", true));
		assertEquals("끝&", QatLegacy.toTags("끝&", true));
	}
}
