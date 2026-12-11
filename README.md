# QuadaAdvancedText

Animated and styled text for Minecraft 26.4 (Fabric client mod + Paper plugin).

Effects ride in the vanilla `insertion` field of a text style, as a spec that starts with `qat:`.
Servers, proxies and the vanilla protocol carry it unchanged; text without a `qat:` insertion is drawn exactly as vanilla.

```
/tellraw @s {text:"Hello",insertion:"qat:effect=wave a=2;scale=2"}
```

- `effect=<name> k=v …` — formula effects (wave, iterate, flip, skew, grow, shake, fade, blink, bounce, circle, turbulence, wiggle, swing, pendulum, pulse) · `effect=expr dy='sin(t*6)*2'` for your own formula
- `scale=<0.25..8>` — changes the real text width (centering, wrapping and backgrounds follow)
- `offset=<dots>` — moves the glyphs up or down
- `…|<text>` — the original Shift-click insertion text, kept working

Work in progress. License: MPL-2.0.

# 한국어

Minecraft 26.4 글 효과 — Fabric 클라 모드 + Paper 플러그인.

효과는 글 스타일의 바닐라 `insertion` 칸에 `qat:` 로 시작하는 명세로 싣습니다.
서버 · 프록시 · 바닐라 통신이 그대로 나르고, `qat:` 가 없는 글은 바닐라와 똑같이 그립니다.

- `effect=<이름> k=v …` — 수식 효과 15가지 · `effect=expr dy='…'` 로 식을 직접 적기
- `scale=<0.25..8>` — 실제 글 폭이 바뀝니다(가운데 맞춤 · 줄바꿈 · 배경이 따라옵니다)
- `offset=<도트>` — 글자를 위아래로 옮깁니다
- `…|<글>` — 원래 Shift + 클릭 삽입 글은 그대로 동작합니다

만드는 중입니다. 라이선스: MPL-2.0.
