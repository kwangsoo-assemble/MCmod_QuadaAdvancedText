# MCmod_QuadaAdvancedText

> Text effects for Minecraft **26.4.1** — animated text (wave, shake, glitch …), a scale that changes the real text width, outlines, glow and gradients, from one Fabric client mod and one Paper plugin.

> This mod was written with an AI coding tool (Claude Code) and is checked by the maintainer in real use.

## At a glance

| Item | Value |
|---|---|
| Version | `0.1.5` |
| Client mod | Minecraft 26.4.1 · Fabric · **client only** · Fabric Loader 0.20.1+ · Java 25 (no Fabric API needed) |
| Server plugin | Paper 26.4.1 · no dependencies — **optional** (`/tellraw` works right away) |
| Works with | Iris (effects stay visible with shaders on) · Mod Menu (settings screen) |
| Settings | `config/quada_advanced_text.json` · Mod Menu → QuadaAdvancedText |

Effects ride in the vanilla `insertion` field of a text style, as a spec that starts with `qat:`.
Servers, proxies and the vanilla protocol carry it unchanged, and text without a `qat:` insertion is drawn **exactly** as vanilla.
Players without the mod just see plain vanilla text.

```
/tellraw @s {text:"Wave",insertion:"qat:effect=wave a=2;scale=2"}
```

It animates every frame in chat, titles, the action bar, item names and lore, text displays and signs.

## Spec syntax

```
qat:<item>;<item>;…|<original insertion>     ← «|original insertion» only when there is one
item = <axis>=<name>[ <key>=<value> …]   or   <axis>=<value>
```

| Axis | Value | Several | Example |
|---|---|---|---|
| `effect` | effect name + parameters | **stack** — position and rotation add, scale, alpha and brightness multiply | `effect=wave a=2` |
| `shadow_type` | shadow name + parameters | one (the last wins) | `shadow_type=outline c=#000000` |
| `dye` | dye name + parameters | one | `dye=gradient colors=#FF5555,#5555FF angle=45` |
| `scale` | 0.25 – 8 | one | `scale=2` |
| `offset` | up/down in dots (negative = up) | one | `offset=-3` |

- `effect=expr dy='sin(t*6+i*0.5)*2'` — write your own formula · spaces and `;` are fine inside single quotes
- A value cannot contain `|` (what follows is read as the original insertion) · unknown axes, names and keys are ignored and logged once on the client
- `scale` changes the **real text width** — the next glyph position, centering, wrapping, text display backgrounds, underline and strikethrough follow it
- Shift-click insertion: `qat:…|/say hi` puts only `/say hi` in the chat box · effect text with no original insertion does not show the hand cursor even with Shift held

## Effects `effect`

### 15 formula effects

| Name | Motion | Parameters (default) |
|---|---|---|
| `wave` | up-and-down wave | `a=1 w=0.1 f=6.25` |
| `iterate` | glyphs rise one after another | `a=1 w=0.4 f=15 space=1` |
| `flip` | glyphs flip one after another | `w=0.4 f=15 space=1` |
| `skew` | lean left and right, optional vertical stretch around height `y` (`f=0.667 y=8 smin=0.556 smax=1.25 sf=1.33` looks like 1.21.8 Skewing) | `a=1 f=1.33 y=4 smin=1 smax=1 sf=1.33` |
| `grow` | grow and shrink | `f=10.67` |
| `shake` | jitter | `a=1 f=26.7` |
| `fade` | fade out and back | `p=2 min=0` |
| `blink` | blink | `p=0.75` |
| `bounce` | bounce | `a=3 f=5 w=0.35` |
| `circle` | small circles | `a=1 f=4 w=0.6` |
| `turbulence` | shake and turn | `a=1.5 r=10 f=6` |
| `wiggle` | twist in place | `a=12 f=12` |
| `swing` | swing left and right | `a=15 f=4 w=0.5` |
| `pendulum` | pendulum hanging from the top | `a=20 f=3 w=0.3` |
| `pulse` | brightness pulse | `a=0.35 p=1.5 w=0` |

`a` is the size (dots, or degrees for angles) · `f` is the speed · `w` is the per-glyph phase · `p` is the period in seconds.

### Code effects

| Name | Look | Parameters (default) |
|---|---|---|
| `glitch` | glyphs jump sideways and up/down | `mode=line f=26.7 offset=2 p=0.3 py=0.15` |
| `glitch_digital` | the text slips in slices, with red/cyan fringes | `mode=slice slices=3 …` |
| `chromatic` | red/cyan ghosts | `dist=0.5 jit=0.3 f=10 base=white` |
| `liquid` | ripples as if under water | `a=1 f=0.833 k1=40 k2=25` |
| `noise` | rows and cells slip, brightness flickers | `f=1.25 min=0.85 max=1.15 a=1` |
| `typewriter` | types out one glyph at a time, pausing at commas and periods | `cps=20 delay=0 pause=1 loop=0` |
| `scramble` | shows random glyphs that resolve in turn | `mode=reveal cps=20 delay=0 order=ltr rate=20 loop=0 hold=0.25` |

### Reveal — `typewriter` · `scramble`

```
/tellraw @s {text:"Opening the secret file.",insertion:"qat:effect=typewriter cps=12;effect=scramble"}
```

- `cps` is glyphs per second · `delay` is the wait before it starts (seconds) · `loop` is the rest after it finishes before it runs again (0 = once)
- `typewriter` — spaces appear at once; a comma pauses for 4 glyphs, a period for 6 (`pause=0` turns pauses off)
- `scramble` — `mode=hide` runs it backwards and hides the text · `order` is `ltr` · `rtl` · `random` · `rate` is how many times per second the random glyphs change
- Together, each typed glyph stays scrambled for `hold` seconds, then resolves
- Time counts from when that text was first drawn — sending the same text again starts over; closing and reopening chat carries on
- Every glyph keeps its place from the start — line width, centering and the text display background do not shift
- ⚠ Chat text that wraps counts each line on its own (the second line starts together with the first)

### Add and override with a resource pack

`assets/<namespace>/qat_effects/<name>.json` in a resource pack adds an effect or overrides one of the same name.
Reload resources with F3 + T and it applies at once.
A name without a namespace is read as `quada_advanced_text` (other namespaces: `effect=ns:name`).

```json
{
  "params": { "a": 1.0, "f": 1.0, "w": 0.1 },
  "margin": 2,
  "channels": { "dy": "sin(x * w - t * f * 6.25) * a" }
}
```

| Channel | Meaning | Default |
|---|---|---|
| `dx` · `dy` | drawn position (dots) | 0 |
| `rot` | rotation around the glyph center (degrees) | 0 |
| `sx` · `sy` | drawn size — width and the next glyph position stay | 1 |
| `shear` | push the top edge (dots) | 0 |
| `alpha` · `bright` | alpha and brightness factors | 1 |
| `pivot_y` | height of the scale/rotation pivot (dots from the glyph top) | 4 |

- Values a formula reads: `t` (seconds) · `i` (glyph index) · `x` (position in the line, dots) · `cp` (code point) · parameter names · `pi` · `tau`
- Functions: `sin cos tan abs sign floor ceil round fract sqrt exp min max pow atan2 mod step clamp mix smoothstep noise rnd hash` · operators `+ - * / % ^ ? :` · comparisons
- `rnd(k)` is a 0–1 random number that changes every 50 ms — the body, shadow and outline of the same glyph see the same value at the same moment
- To only change the values of a code effect, write `{"code": "glitch", "params": {…}}`
- `margin` is the most dots an effect moves outside the glyph cell
- A file with a broken formula drops only that effect and logs one warning line

## Shadows `shadow_type`

| Name | Look | Parameters |
|---|---|---|
| `vanilla` | vanilla shadow (default) | — |
| `none` | no shadow | — |
| `horizontal` · `vertical` | one step sideways or down only | `c` · `alpha` |
| `outline` | 8-direction outline | `w` (default 1) · `c` · `alpha` |
| `thick_outline` · `thin_outline` | thick and thin outline (`w` 1 and ½) | `c` · `alpha` |
| `glow` | soft glow | `r` (default 3, max 6) · `soft` · `pulse` · `flicker` · `c` |
| `sign_glow` | glowing sign outline | `c` |

- Shadows, outlines and the bold overdraw are measured in **one dot of that glyph** — they hug the strokes of fine-dot Korean bitmap fonts (Galmuri, Unifont) too
- An outline turns the vanilla diagonal shadow off (so it does not show through as a thin-line copy)
- Shadow color: `c` → vanilla `shadow_color` → vanilla default (a quarter of the text color)
- The vanilla glowing sign outline is also fixed to one glyph dot — no more gaps around Korean text (setting `signGlowFix`)
- Sprites in text (`object` components — atlas sprites and player heads) have **no shadow by default** — if that component or a parent sets vanilla `shadow_color` or a `shadow_type` (`vanilla` included), it is drawn as set (setting `spriteShadowOff`)
- Text sprites are always 8 × 8 in vanilla — sprites a resource pack lists in `assets/<ns>/qat_sprites/<name>.json` are drawn **like a bitmap font** (setting `spriteSize`)
  - Format: `{"sprites": {"icon/kbm/": {"height": 12, "ascent": 9}}}` — keys are sprite paths in that namespace (prefixes work; the longest wins) · no `height` = image height · no `ascent` = `height`
  - Same math as the `bitmap` font provider — scale = `height` ÷ image height · width = image width × scale · top = `ascent` · next glyph position = rightmost opaque column × scale + 1
  - Animated sprites (`.png.mcmeta`) use one frame as the image · text width (`font.width` — centering · wrapping · Figura `client.getTextWidth`) uses the same values

## Dyes `dye`

| Name | Look | Parameters (default) |
|---|---|---|
| `rainbow` | flowing rainbow | `f=0.33 len=24 angle=45 sat=0.7 val=1` |
| `gradient` | gradient between several colors | `colors=#…,#…` · `angle=0` (0 horizontal, 90 vertical) · `f=0` (0 = still) · `len=12` · `hue=0` (1 = HSV blend) |
| `metal` | metal bands (the glyph cell split into 8 rows) | `preset=gold` (`silver` `copper` `gray`) or `light` · `mid` · `dark` |
| `pulse` | cycles between colors over time | `colors` · `f=0.5` |

Colors are set per vertex — with an `angle` they change diagonally even inside one glyph.
Shadows, outlines and underlines follow the dye (a shadow given `c` keeps it).

## Settings

`config/quada_advanced_text.json` · Mod Menu → QuadaAdvancedText.

| Key | Value | Meaning |
|---|---|---|
| `mode` | `all` (default) · `color_only` · `off` | `color_only` = motion off (color and scale stay) · `off` = same as vanilla |
| `glowMaxRadius` | 0 – 6 (default 6) | upper limit of the glow radius |
| `signGlowFix` | `true` | fix the glowing sign outline dot size |
| `spriteShadowOff` | `true` | text sprites get no shadow unless one is set |
| `spriteSize` | `true` | sprites listed in `qat_sprites` are drawn at their size, like a font |
| `logUnknown` | `true` | log unknown axes, names and keys once |

## Server plugin (Paper)

Adds effects with MiniMessage tags.

| Tag | Meaning |
|---|---|
| `<effect:wave:a=2:f=1>…</effect>` | add one effect |
| `<shadow_type:outline:c=#000000>…</shadow_type>` | shadow |
| `<dye:rainbow:sat=0.7>…</dye>` | dye |
| `<scale:2>…</scale>` · `<offset:-3>…</offset>` | scale · up/down |
| `<qat:'effect=wave;scale=2'>…</qat>` | a whole spec |

- Inner tags inherit the outer axes, and the inner one wins on the same axis (`effect` stacks)
- Works together with the standard `<insert:…>` — both survive (it goes into the original insertion slot)
- The standard `<shadow:…>`, `<color>`, `<gradient>` and `<rainbow>` stay vanilla — the names do not clash
- Legacy `§a`, `§l` and `§x§R§R§G§G§B§B` are turned into tags so you can mix them · the `&` form only when enabled

```java
Component c = QatText.parse("§aGreen <effect:wave:a=3>wave</effect>");  // legacy + standard + QAT tags
TagResolver qat = QatText.resolver();                                    // plug into another MiniMessage
String tags = QatText.legacyToTags("&aGreen", true);                     // including the & form
```

- The plugin registers its `TagResolver` in the Bukkit `ServicesManager` — other plugins can find it without a compile dependency ([CommandHelper quadaFork](https://github.com/kwangsoo-assemble/MCplugin_CommandHelper_quadaFork) 3.3.5.2 uses it so `msg()`, `title()`, items and text displays accept QAT tags)
- `/qat test [-a] <text>` (op) — sends it to yourself as chat, title and action bar · `-a` turns on the `&` form

## Build

```
./gradlew build      # JDK 25 · common, mod and plugin modules · unit tests run too
```

- Client mod `fabric/build/libs/quada_advanced_text-<version>+26.4.jar`
- Server plugin `paper/build/libs/quada_advanced_text-paper-<version>+26.4.jar`
- Mod Menu is compile-only — put it in `fabric/.libs/` under the `modmenu_jar` name from `gradle.properties`

## Credits · license

MPL-2.0 (`LICENSE`).

- The look and default values of the effects are ported from the text effects of our own 1.21.8 core resource pack shaders
- A few effects (bounce, circle, turbulence, wiggle, swing, pendulum, glow, glitch slices) borrow only ideas from the documentation of other text effect mods — all code is new

---

# 한국어

> Minecraft **26.4.1** 글 효과 — 움직이는 글(물결 · 흔들기 · 글리치 …) · 진짜 폭이 바뀌는 크기 · 테두리 · 후광 · 그라데이션을 Fabric 클라 모드 하나와 Paper 플러그인 하나로 준다.

> 이 모드는 AI 코딩 도구(Claude Code)로 작성했고 유지보수자가 실제 사용으로 확인한다.

## 한눈에

| 항목 | 값 |
|---|---|
| 버전 | `0.1.5` |
| 클라 모드 | Minecraft 26.4.1 · Fabric · **클라이언트 전용** · Fabric Loader 0.20.1+ · Java 25(Fabric API 필요 없음) |
| 서버 플러그인 | Paper 26.4.1 · 의존 없음 — **없어도 된다**(`/tellraw` 로 바로 쓸 수 있다) |
| 함께 쓰면 | Iris(셰이더를 켜도 효과가 보인다) · Mod Menu(설정 화면) |
| 설정 | `config/quada_advanced_text.json` · Mod Menu → QuadaAdvancedText |

효과는 글 스타일의 바닐라 `insertion` 칸에 `qat:` 로 시작하는 명세로 싣는다.
서버 · 프록시 · 바닐라 통신이 그대로 나르고, `qat:` 가 없는 글은 바닐라와 **똑같이** 그린다.
모드가 없는 플레이어에게는 그냥 바닐라 글로 보인다.

```
/tellraw @s {text:"물결",insertion:"qat:effect=wave a=2;scale=2"}
```

채팅 · 타이틀 · 액션바 · 아이템 이름과 설명 · 텍스트 디스플레이 · 표지판에서 매 프레임 움직인다.

## 명세 문법

```
qat:<항목>;<항목>;…|<원래 삽입 글>          ← «|원래 삽입 글» 은 있을 때만
항목 = <축>=<이름>[ <키>=<값> …]   또는   <축>=<값>
```

| 축 | 값 | 여럿 | 예 |
|---|---|---|---|
| `effect` | 효과 이름 + 매개변수 | **쌓인다** — 자리 · 회전은 더하고, 크기 · 알파 · 밝기는 곱한다 | `effect=wave a=2` |
| `shadow_type` | 그림자 이름 + 매개변수 | 하나(뒤의 것) | `shadow_type=outline c=#000000` |
| `dye` | 염색 이름 + 매개변수 | 하나 | `dye=gradient colors=#FF5555,#5555FF angle=45` |
| `scale` | 0.25 ~ 8 | 하나 | `scale=2` |
| `offset` | 위아래 도트(음수 = 위) | 하나 | `offset=-3` |

- `effect=expr dy='sin(t*6+i*0.5)*2'` — 식을 직접 적는다 · 작은따옴표 안에는 공백과 `;` 를 써도 된다
- 값에 `|` 는 못 쓴다(뒤를 원래 삽입 글로 읽는다) · 모르는 축 · 이름 · 키는 무시하고 클라 로그에 한 번 남긴다
- `scale` 은 **실제 글 폭**을 바꾼다 — 다음 글자 자리 · 가운데 맞춤 · 줄바꿈 · 텍스트 디스플레이 배경 · 밑줄 · 취소선이 따라온다
- Shift + 클릭 삽입: `qat:…|/say 안녕` 은 입력창에 `/say 안녕` 만 넣는다 · 원래 삽입 글이 없는 효과 글은 Shift 를 눌러도 손가락 커서가 안 뜬다

## 효과 `effect`

### 수식 효과 15

| 이름 | 움직임 | 매개변수(기본) |
|---|---|---|
| `wave` | 위아래 물결 | `a=1 w=0.1 f=6.25` |
| `iterate` | 차례로 떠오르기 | `a=1 w=0.4 f=15 space=1` |
| `flip` | 차례로 뒤집기 | `w=0.4 f=15 space=1` |
| `skew` | 좌우 기울이기, 축 높이 `y` 에서 세로로 늘었다 줄었다(`f=0.667 y=8 smin=0.556 smax=1.25 sf=1.33` 이면 1.21.8 Skewing 꼴) | `a=1 f=1.33 y=4 smin=1 smax=1 sf=1.33` |
| `grow` | 커졌다 작아지기 | `f=10.67` |
| `shake` | 떨림 | `a=1 f=26.7` |
| `fade` | 흐려졌다 돌아오기 | `p=2 min=0` |
| `blink` | 깜박임 | `p=0.75` |
| `bounce` | 통통 튀기 | `a=3 f=5 w=0.35` |
| `circle` | 작은 원 그리기 | `a=1 f=4 w=0.6` |
| `turbulence` | 흔들리며 돌기 | `a=1.5 r=10 f=6` |
| `wiggle` | 제자리 비틀기 | `a=12 f=12` |
| `swing` | 좌우 흔들이 | `a=15 f=4 w=0.5` |
| `pendulum` | 윗변에 매달린 흔들이 | `a=20 f=3 w=0.3` |
| `pulse` | 밝기 맥동 | `a=0.35 p=1.5 w=0` |

`a` 는 크기(도트 · 각도는 도) · `f` 는 빠르기 · `w` 는 글자마다 어긋나는 정도 · `p` 는 주기(초)다.

### 코드 효과

| 이름 | 꼴 | 매개변수(기본) |
|---|---|---|
| `glitch` | 글자가 가로 · 세로로 튄다 | `mode=line f=26.7 offset=2 p=0.3 py=0.15` |
| `glitch_digital` | 글이 띠 조각으로 밀리고 빨강 · 청록이 번진다 | `mode=slice slices=3 …` |
| `chromatic` | 빨강 · 청록 잔상 | `dist=0.5 jit=0.3 f=10 base=white` |
| `liquid` | 물속처럼 일렁인다 | `a=1 f=0.833 k1=40 k2=25` |
| `noise` | 줄 · 칸이 밀리고 밝기가 흔들린다 | `f=1.25 min=0.85 max=1.15 a=1` |
| `typewriter` | 한 글자씩 쳐 나온다 · 쉼표 · 마침표에서 쉰다 | `cps=20 delay=0 pause=1 loop=0` |
| `scramble` | 무작위 글자로 보이다 차례로 풀린다 | `mode=reveal cps=20 delay=0 order=ltr rate=20 loop=0 hold=0.25` |

### 나타나기 — `typewriter` · `scramble`

```
/tellraw @s {text:"비밀 문서를 연다.",insertion:"qat:effect=typewriter cps=12;effect=scramble"}
```

- `cps` 는 초당 글자 수 · `delay` 는 시작 전 기다림(초) · `loop` 는 다 나온 뒤 쉬었다 다시 하는 초(0 이면 한 번)
- `typewriter` — 빈칸은 바로 나오고 쉼표는 4글자 · 마침표는 6글자만큼 쉰다(`pause=0` 이면 쉬지 않는다)
- `scramble` — `mode=hide` 는 거꾸로 감춘다 · `order` 는 `ltr` · `rtl` · `random` · `rate` 는 무작위 글자를 초당 바꾸는 횟수
- 둘을 함께 쓰면 쳐 나온 글자가 `hold` 초 동안 무작위 글자로 있다가 풀린다
- 시간은 그 글이 처음 그려진 때부터 센다 — 같은 글을 다시 보내면 처음부터, 채팅창을 열고 닫아도 이어 간다
- 글자 자리는 처음부터 잡혀 있다 — 줄 폭 · 가운데 맞춤 · 텍스트 디스플레이 배경이 흔들리지 않는다
- ⚠ 채팅에서 줄바꿈된 글은 줄마다 따로 센다(둘째 줄도 첫 줄과 같이 시작한다)

### 리소스팩으로 더하고 덮기

리소스팩의 `assets/<네임스페이스>/qat_effects/<이름>.json` 이 효과를 더하거나 같은 이름을 덮는다.
F3 + T 로 리소스를 다시 불러오면 바로 먹는다.
네임스페이스를 빼고 쓴 이름은 `quada_advanced_text` 로 읽는다(다른 네임스페이스는 `effect=ns:이름`).

```json
{
  "params": { "a": 1.0, "f": 1.0, "w": 0.1 },
  "margin": 2,
  "channels": { "dy": "sin(x * w - t * f * 6.25) * a" }
}
```

| 채널 | 뜻 | 기본 |
|---|---|---|
| `dx` · `dy` | 보이는 자리(도트) | 0 |
| `rot` | 글자 중심 회전(도) | 0 |
| `sx` · `sy` | 보이는 크기 — 폭 · 다음 글자 자리는 그대로 | 1 |
| `shear` | 윗변 밀기(도트) | 0 |
| `alpha` · `bright` | 알파 · 밝기 배율 | 1 |
| `pivot_y` | 크기 · 회전 축 높이(글자 윗끝에서 도트) | 4 |

- 식이 읽는 값: `t`(초) · `i`(글자 순번) · `x`(줄 안 자리 · 도트) · `cp`(코드포인트) · 매개변수 이름 · `pi` · `tau`
- 함수: `sin cos tan abs sign floor ceil round fract sqrt exp min max pow atan2 mod step clamp mix smoothstep noise rnd hash` · 연산 `+ - * / % ^ ? :` · 비교
- `rnd(k)` 는 50ms 마다 바뀌는 0 ~ 1 난수다 — 같은 순간 같은 글자면 본문 · 그림자 · 테두리가 같은 값을 본다
- 코드 효과의 값만 바꾸려면 `{"code": "glitch", "params": {…}}` 로 쓴다
- `margin` 은 효과가 글자 칸 밖으로 나가는 최대 도트다
- 식이 틀린 파일은 그 효과만 빠지고 로그에 경고 한 줄을 남긴다

## 그림자 `shadow_type`

| 이름 | 꼴 | 매개변수 |
|---|---|---|
| `vanilla` | 바닐라 그림자(기본) | — |
| `none` | 그림자 없음 | — |
| `horizontal` · `vertical` | 가로 · 세로로만 한 칸 | `c` · `alpha` |
| `outline` | 8방향 테두리 | `w`(기본 1) · `c` · `alpha` |
| `thick_outline` · `thin_outline` | 굵은 · 얇은 테두리(`w` 1 · ½) | `c` · `alpha` |
| `glow` | 부드러운 후광 | `r`(기본 3 · 최대 6) · `soft` · `pulse` · `flicker` · `c` |
| `sign_glow` | 빛나는 표지판 테두리 | `c` |

- 그림자 · 테두리 · 굵게 덧그림은 **그 글자의 도트 1칸** 단위다 — 도트가 잔 한글 비트맵 폰트(갈무리 · 유니폰트)도 획에 붙는다
- 테두리를 쓰면 바닐라 대각 그림자는 끈다(테두리 위에 겹쳐 얇은 선 글자로 보이지 않게)
- 그림자 색: `c` → 바닐라 `shadow_color` → 바닐라 기본(본문 색 ¼)
- 바닐라 빛나는 표지판 테두리도 도트 1칸으로 고친다 — 한글 테두리 틈이 사라진다(설정 `signGlowFix`)
- 글 안 스프라이트(`object` 컴포넌트 — 아틀라스 그림 · 플레이어 머리)는 **그림자 없음이 기본**이다 — 그 컴포넌트나 위 컴포넌트가 바닐라 `shadow_color` 나 `shadow_type`(`vanilla` 포함)을 정하면 그대로 그린다(설정 `spriteShadowOff`)
- 글 안 스프라이트는 바닐라에서 늘 8 × 8 이다 — 리소스팩이 `assets/<ns>/qat_sprites/<이름>.json` 에 고른 스프라이트는 **비트맵 폰트처럼** 그린다(설정 `spriteSize`)
  - 꼴: `{"sprites": {"icon/kbm/": {"height": 12, "ascent": 9}}}` — 키는 그 네임스페이스 안 스프라이트 경로(접두사도 되고 긴 것이 이긴다) · `height` 를 빼면 그림 높이 · `ascent` 를 빼면 `height`
  - 셈은 폰트 `bitmap` 과 같다 — 배율 = `height` ÷ 그림 높이 · 폭 = 그림 폭 × 배율 · 윗선 = `ascent` · 다음 글자 자리 = 불투명한 오른쪽 끝 열 × 배율 + 1
  - 움직이는 스프라이트(`.png.mcmeta`)는 프레임 한 칸이 그림이다 · 글 폭(`font.width` — 가운데 맞춤 · 줄바꿈 · Figura `client.getTextWidth`)도 같은 값을 쓴다

## 염색 `dye`

| 이름 | 꼴 | 매개변수(기본) |
|---|---|---|
| `rainbow` | 흐르는 무지개 | `f=0.33 len=24 angle=45 sat=0.7 val=1` |
| `gradient` | 색 여럿 사이 그라데이션 | `colors=#…,#…` · `angle=0`(0 가로 · 90 세로) · `f=0`(0 = 멈춤) · `len=12` · `hue=0`(1 = HSV 보간) |
| `metal` | 금속 줄(글자 칸을 8줄로 나눠 칠한다) | `preset=gold`(`silver` `copper` `gray`) 또는 `light` · `mid` · `dark` |
| `pulse` | 색 사이를 시간으로 오간다 | `colors` · `f=0.5` |

색은 정점마다 준다 — `angle` 이 있으면 한 글자 안에서도 비스듬히 변한다.
그림자 · 테두리 · 밑줄도 염색을 따른다(`c` 를 준 그림자는 그대로).

## 설정

`config/quada_advanced_text.json` · Mod Menu → QuadaAdvancedText.

| 키 | 값 | 뜻 |
|---|---|---|
| `mode` | `all`(기본) · `color_only` · `off` | `color_only` = 움직임만 끔(색 · 크기는 남음) · `off` = 바닐라와 같다 |
| `glowMaxRadius` | 0 ~ 6(기본 6) | 후광 반경 상한 |
| `signGlowFix` | `true` | 빛나는 표지판 테두리 도트 고침 |
| `spriteShadowOff` | `true` | 글 스프라이트는 그림자를 정하지 않으면 그림자 없음 |
| `spriteSize` | `true` | `qat_sprites` 가 고른 글 스프라이트를 폰트처럼 그 크기로 |
| `logUnknown` | `true` | 모르는 축 · 이름 · 키를 로그에 한 번 |

## 서버 플러그인(Paper)

MiniMessage 태그로 효과를 붙인다.

| 태그 | 뜻 |
|---|---|
| `<effect:wave:a=2:f=1>…</effect>` | 효과 하나 더하기 |
| `<shadow_type:outline:c=#000000>…</shadow_type>` | 그림자 |
| `<dye:rainbow:sat=0.7>…</dye>` | 염색 |
| `<scale:2>…</scale>` · `<offset:-3>…</offset>` | 크기 · 위아래 |
| `<qat:'effect=wave;scale=2'>…</qat>` | 명세를 통째로 |

- 바깥 태그의 축을 안쪽이 물려받고, 같은 축은 안쪽이 이긴다(`effect` 는 쌓인다)
- 표준 `<insert:…>` 와 같이 써도 둘 다 산다(원래 삽입 글 칸으로 들어간다)
- 표준 `<shadow:…>` · `<color>` · `<gradient>` · `<rainbow>` 는 바닐라 그대로다 — 이름이 안 겹친다
- 레거시 `§a` · `§l` · `§x§R§R§G§G§B§B` 를 태그로 바꿔 섞어 쓸 수 있다 · `&` 꼴은 켤 때만

```java
Component c = QatText.parse("§a초록 <effect:wave:a=3>물결</effect>");   // 레거시 + 표준 + QAT 태그
TagResolver qat = QatText.resolver();                                   // 다른 MiniMessage 에 끼우기
String tags = QatText.legacyToTags("&a초록", true);                     // & 꼴까지
```

- 플러그인은 Bukkit `ServicesManager` 에 `TagResolver` 를 올린다 — 다른 플러그인이 컴파일 의존 없이 찾아 쓸 수 있다([CommandHelper quadaFork](https://github.com/kwangsoo-assemble/MCplugin_CommandHelper_quadaFork) 3.3.5.2 의 `msg()` · `title()` · 아이템 · 텍스트 디스플레이가 이것으로 QAT 태그를 받는다)
- `/qat test [-a] <글>`(op) — 자기에게 채팅 · 타이틀 · 액션바로 보내 본다 · `-a` 는 `&` 꼴 켜기

## 빌드

```
./gradlew build      # JDK 25 · 공용 · 모드 · 플러그인 세 모듈 · 단위 시험이 같이 돈다
```

- 클라 모드 `fabric/build/libs/quada_advanced_text-<판>+26.4.jar`
- 서버 플러그인 `paper/build/libs/quada_advanced_text-paper-<판>+26.4.jar`
- Mod Menu 는 컴파일 전용이다 — `fabric/.libs/` 에 `gradle.properties` 의 `modmenu_jar` 이름으로 둔다

## 출처 · 라이선스

MPL-2.0 (`LICENSE`).

- 효과 꼴과 기본값은 우리 1.21.8 코어 리소스팩 셰이더의 텍스트 효과를 옮겨 온 것이다
- 몇 효과(바운스 · 원 · 난류 · 위글 · 스윙 · 흔들이 · 후광 · 글리치 쪼개기)는 다른 텍스트 효과 모드들의 문서에서 생각만 빌렸다 — 코드는 모두 새로 썼다
