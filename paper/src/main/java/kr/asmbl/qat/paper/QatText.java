package kr.asmbl.qat.paper;

import kr.asmbl.qat.common.QatLegacy;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * 서버 쪽 공개 API — 다른 플러그인 · CH 포크가 쓴다.
 * 레거시 색코드(§ · 켤 때만 &amp;)를 태그로 바꾼 뒤 표준 + QAT 태그로 읽는다.
 */
public final class QatText {

	private QatText() {
	}

	private static final MiniMessage MINI = MiniMessage.builder()
		.tags(TagResolver.resolver(TagResolver.standard(), QatTags.resolver()))
		.build();

	/** 레거시 § 꼴 + 표준 · QAT 태그 */
	public static Component parse(String text) {
		return parse(text, false);
	}

	/** ampersand 가 참이면 &amp; 꼴 레거시 코드도 읽는다(보통 글의 &amp; 를 깨므로 켤 때만) */
	public static Component parse(String text, boolean ampersand) {
		return MINI.deserialize(QatLegacy.toTags(text, ampersand));
	}

	/** QAT 태그만 — 다른 MiniMessage 에 끼운다 */
	public static TagResolver resolver() {
		return QatTags.resolver();
	}

	/** 표준 + QAT 태그를 읽는 MiniMessage */
	public static MiniMessage miniMessage() {
		return MINI;
	}

	public static String legacyToTags(String text, boolean ampersand) {
		return QatLegacy.toTags(text, ampersand);
	}
}
