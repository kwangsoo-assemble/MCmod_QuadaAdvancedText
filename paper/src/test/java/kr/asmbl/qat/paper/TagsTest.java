package kr.asmbl.qat.paper;

import java.util.ArrayList;
import java.util.List;

import kr.asmbl.qat.common.QatSpec;
import kr.asmbl.qat.common.QatSpecCodec;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TagsTest {

	/** 글자가 있는 조각마다 «글 · 실제로 받는 insertion · 색» (부모에서 물려받는 것까지) */
	private record Leaf(String text, String insertion, TextColor color) {
	}

	private static List<Leaf> leaves(Component c) {
		List<Leaf> out = new ArrayList<>();
		walk(c, null, null, out);
		return out;
	}

	private static void walk(Component c, String ins, TextColor col, List<Leaf> out) {
		String i = c.insertion() != null ? c.insertion() : ins;
		TextColor k = c.color() != null ? c.color() : col;
		if (c instanceof TextComponent t && !t.content().isEmpty()) {
			out.add(new Leaf(t.content(), i, k));
		}
		for (Component ch : c.children()) {
			walk(ch, i, k, out);
		}
	}

	private static Leaf find(List<Leaf> ls, String text) {
		return ls.stream().filter(l -> l.text().contains(text)).findFirst().orElseThrow(() -> new AssertionError(text + " in " + ls));
	}

	@Test
	void effectWithParams() {
		List<Leaf> ls = leaves(QatText.parse("a <effect:wave:a=2:f=1>bc</effect> d"));
		assertNull(find(ls, "a").insertion());
		assertEquals("qat:effect=wave a=2 f=1", find(ls, "bc").insertion());
		assertNull(find(ls, "d").insertion());
	}

	@Test
	void nestedStacksEffectsAndInnerWins() {
		List<Leaf> ls = leaves(QatText.parse("<effect:wave><shadow_type:outline>A<effect:shake><shadow_type:glow>B</shadow_type></effect></shadow_type></effect>"));
		QatSpec a = QatSpecCodec.parse(find(ls, "A").insertion());
		QatSpec b = QatSpecCodec.parse(find(ls, "B").insertion());
		assertEquals(1, a.effects.size());
		assertEquals("outline", a.shadow.name());
		assertEquals(List.of("wave", "shake"), b.effects.stream().map(QatSpec.Item::name).toList());
		assertEquals("glow", b.shadow.name());
	}

	@Test
	void insertKeepsOriginal() {
		List<Leaf> ls = leaves(QatText.parse("<effect:wave><insert:/say hi>X</insert>Y</effect>"));
		assertEquals("qat:effect=wave|/say hi", find(ls, "X").insertion());
		assertEquals("qat:effect=wave", find(ls, "Y").insertion());
	}

	@Test
	void scaleOffsetAndWhole() {
		QatSpec s = QatSpecCodec.parse(find(leaves(QatText.parse("<scale:2><offset:-3>X</offset></scale>")), "X").insertion());
		assertEquals(2f, s.scale);
		assertEquals(-3f, s.offset);
		QatSpec w = QatSpecCodec.parse(find(leaves(QatText.parse("<qat:'effect=wave a=3;dye=rainbow'>X</qat>")), "X").insertion());
		assertEquals("wave", w.effects.get(0).name());
		assertEquals("3", w.effects.get(0).params().get("a"));
		assertEquals("rainbow", w.dye.name());
	}

	@Test
	void expressionArgumentWithQuotes() {
		QatSpec s = QatSpecCodec.parse(find(leaves(QatText.parse("<effect:expr:'dy=sin(t*6+i*0.5)*2'>X</effect>")), "X").insertion());
		assertEquals("sin(t*6+i*0.5)*2", s.effects.get(0).params().get("dy"));
	}

	@Test
	void legacyMixed() {
		List<Leaf> ls = leaves(QatText.parse("§a초록 <effect:wave>물결</effect> §l굵게"));
		assertEquals(NamedTextColor.GREEN, find(ls, "초록").color());
		assertEquals("qat:effect=wave", find(ls, "물결").insertion());
		assertEquals(NamedTextColor.GREEN, find(ls, "물결").color());
		assertNull(find(ls, "굵게").insertion());
	}

	@Test
	void ampersandOnlyWhenAsked() {
		assertNull(find(leaves(QatText.parse("R&D")), "R&D").color());
		assertEquals(NamedTextColor.GREEN, find(leaves(QatText.parse("&a초록", true)), "초록").color());
	}

	@Test
	void badValuesDoNotThrow() {
		assertDoesNotThrow(() -> QatText.parse("<scale:abc>X</scale> <effect>Y</effect> <effect:wave:oops>Z</effect>"));
		List<Leaf> ls = leaves(QatText.parse("<scale:abc>X</scale>"));
		assertNull(find(ls, "X").insertion());
	}
}
