# quada_advanced_text — 작업 안내

Minecraft 26.4 의 글 효과 — 클라 Fabric 모드(mod id `quada_advanced_text`) + Paper 플러그인 · 한 저장소 세 모듈.
효과 정보는 `Style.insertion` 의 `qat:` 명세에만 싣는다 — 바닐라 Style 11칸 그대로라 서버 · 프록시 · 직렬화가 그대로 나른다.

- 설계 정본: 하네스 `projects/mc_repositories/design/QuadaAdvancedText/plan.md`(계약 2절 · 클라 3절 · 서버 4절 · 상수 6절)
- 빌드: `JAVA_HOME="C:/Program Files/Java/jdk-25.0.4.1+1" ./gradlew build` → `fabric/build/libs/quada_advanced_text-<판>+26.4.jar` · `paper/build/libs/quada_advanced_text-paper-<판>+26.4.jar` · `common` JUnit 이 같이 돈다
- 판: `gradle.properties` `mod_version` — jar 코드가 바뀌면 올린다
- 올리기: 하네스 `repos.py publish quada_advanced_text` 로만 · 배포: 하네스 `deploy_264.py`(본계 · 부계 클라 + 시험 서버 plugins)

## 모듈

- `common/` — 명세 문법(`QatSpec` · `QatSpecCodec`) · 식 해석기(`QatExpr`) · 효과 정의(`QatEffectDef` · `QatBuiltins`) · 레거시 색코드 표(`QatLegacy`) · **Minecraft · Paper 클래스를 import 하지 않는다**(JUnit 이 게임 없이 돈다)
- `fabric/` — 글자를 놓는 자리(`PreparedTextBuilderMixin`) · 감싸개(`QatGlyph`) · 폭(`FontSplitterMixin`) · Shift + 클릭 삽입(`StyleInsertionMixin`)
- `paper/` — MiniMessage 태그 · API(T9)

## 규칙

- **`qat:` 가 아닌 글은 바닐라 그대로** — 믹스인은 명세가 없으면 아무것도 안 한다 · 예외는 설정으로 끌 수 있는 «바닐라 고침» 둘: `signGlowFix`(표지판 테두리) · `spriteShadowOff`(글 스프라이트 그림자 기본 없음)
- **폭은 한 함수** — `QatResolved.advance` 를 `accept` 의 다음 글자 자리와 `StringSplitter` 폭이 같이 쓴다 · 어긋나면 가운데 맞춤 · 배경 · 줄바꿈이 틀어진다
- **시간은 `QatClock`(double 초)** — float 로 곱하지 않는다(오래 켜 두면 계단진다)
- **렌더 스레드 공유 버퍼**(`QatGlyph.TR` · `Bound` 의 변수 칸)는 렌더 스레드에서만 쓴다
- **화면 글에 굵게(§l · bold)를 쓰지 않는다**
- **Embers Text API 소스는 읽지 않는다**(원작자가 AI 분석을 거부) · TextAnimator · Text Styles · Text Effects 는 생각만 참고하고 코드를 옮기지 않는다
