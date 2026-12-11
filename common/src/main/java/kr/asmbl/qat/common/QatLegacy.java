package kr.asmbl.qat.common;

/**
 * 옛 서식 코드 → MiniMessage 태그. MiniMessage 는 § 가 든 글을 거부하고, 레거시 직렬화기는 섞인 태그를
 * 이스케이프하므로 해석 전에 글자 단위로 바꾼다(CH 포크 BukkitText.legacyToTags 와 같은 규칙).
 * <ul>
 *   <li>§0 ~ §f → {@code <reset><!italic><색>} — 레거시에서 색은 굵게 · 기울임 등을 끄고, 옛 Bukkit 처럼 기울임도 끈다</li>
 *   <li>§x§R§R§G§G§B§B → {@code <reset><!italic><#RRGGBB>}</li>
 *   <li>§k §l §m §n §o §r → 해당 태그</li>
 *   <li>ampersand 가 참이면 &amp; 꼴(&amp;a · &amp;x&amp;R… · &amp;#RRGGBB)도 — 보통 글의 &amp; 를 깨므로 켤 때만</li>
 * </ul>
 */
public final class QatLegacy {

	private QatLegacy() {
	}

	private static final String[] COLORS = {"black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
		"gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white"};

	public static String toTags(String s, boolean ampersand) {
		if (s == null || (s.indexOf('§') < 0 && (!ampersand || s.indexOf('&') < 0))) {
			return s;
		}
		StringBuilder b = new StringBuilder(s.length() + 16);
		int len = s.length();
		for (int i = 0; i < len; i++) {
			char c = s.charAt(i);
			boolean sect = c == '§';
			boolean amp = ampersand && c == '&';
			if (!sect && !amp) {
				b.append(c);
				continue;
			}
			if (i + 1 >= len) {
				if (amp) {
					b.append(c);
				}
				break; // 끝에 홀로 남은 § 는 아무것도 안 그린다
			}
			char k = Character.toLowerCase(s.charAt(i + 1));
			if (k == 'x' && i + 13 < len && hexRun(s, i + 2, c)) {
				b.append("<reset><!italic><#");
				for (int j = 0; j < 6; j++) {
					b.append(s.charAt(i + 3 + j * 2));
				}
				b.append('>');
				i += 13;
				continue;
			}
			if (amp && k == '#' && i + 7 < len && hex6(s, i + 2)) {
				b.append("<reset><!italic><#").append(s, i + 2, i + 8).append('>');
				i += 7;
				continue;
			}
			int color = "0123456789abcdef".indexOf(k);
			if (color >= 0) {
				b.append("<reset><!italic><").append(COLORS[color]).append('>');
			} else {
				switch (k) {
					case 'k' -> b.append("<obfuscated>");
					case 'l' -> b.append("<bold>");
					case 'm' -> b.append("<strikethrough>");
					case 'n' -> b.append("<underlined>");
					case 'o' -> b.append("<italic>");
					case 'r' -> b.append("<reset><!italic>");
					default -> {
						if (amp) {
							// 코드가 아닌 & 는 글 그대로 둔다 — «A&Z» 는 남고 «R&D» 는 위에서 분홍 코드로 읽힌다(그래서 켤 때만)
							b.append(c);
							continue;
						}
						// 모르는 § 코드 — 클라도 두 글자를 버린다
					}
				}
			}
			i++;
		}
		return b.toString();
	}

	private static boolean hexRun(String s, int from, char mark) {
		for (int j = 0; j < 6; j++) {
			int p = from + j * 2;
			if (s.charAt(p) != mark || Character.digit(s.charAt(p + 1), 16) < 0) {
				return false;
			}
		}
		return true;
	}

	private static boolean hex6(String s, int from) {
		for (int j = 0; j < 6; j++) {
			if (Character.digit(s.charAt(from + j), 16) < 0) {
				return false;
			}
		}
		return true;
	}
}
