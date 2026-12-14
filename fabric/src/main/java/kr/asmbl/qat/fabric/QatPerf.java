package kr.asmbl.qat.fabric;

import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * 글 효과 시간 재기 — {@code /qat perf [초]}. 몇 칸만 nanoTime 쌍으로 재므로 재는 값이 결과를 안 바꾼다.
 * 꺼져 있으면 {@link #active} 검사 하나뿐이다({@link #start} 가 0 을 주고 · 받는 쪽은 0 을 보고 돌아간다).
 * <p>
 * 칸: 그리기(QatGlyph · 후광 사각형) · 받기(빌더 accept 의 효과 글) · 후광 준비(QatGlowAtlas request · advance) ·
 * 명세 캐시(비우기 · 새로 풀기) · 렌더 스레드 할당(프레임 경계마다 ThreadMXBean 차).
 * 누적은 렌더 스레드에서만 — 다른 스레드가 드물게 더해도 몇 개 틀리는 것뿐이다(재기 전용).
 * Minecraft 클래스를 import 하지 않는다(시험이 게임 없이 돈다) · 파일 자리 · 채팅은 부르는 쪽이 준다.
 */
public final class QatPerf {

	public static volatile boolean active;

	// 누적 — begin 이 비운다
	static long drawNs, glowDrawNs, acceptNs, glowPrepNs;
	static long glyphs, glowQuads, accepts, vanillaAccepts;
	static long glowRequests, glowAdvances, glowBakes, glowReadbacks;
	static long cacheMisses, cacheClears, cacheClearsFull, cacheClearedEntries, cacheClearMax;
	static long frames, ticks, allocBytes, allocFrames;
	private static long allocLast = -1;
	private static long startNanos, endNanos;
	private static Consumer<String> reply;
	private static Path dir;

	/** null = 할당을 못 잰다(JVM 이 지원 안 함) */
	private static com.sun.management.ThreadMXBean mx;
	private static boolean mxChecked;

	private QatPerf() {
	}

	// -- 재는 자리 -- //

	/** 꺼져 있으면 0 — 받는 함수가 0 을 보고 아무것도 안 한다 */
	public static long start() {
		return active ? System.nanoTime() : 0L;
	}

	/** QatGlyph.render 하나 */
	public static void draw(long t0) {
		if (t0 == 0L) {
			return;
		}
		drawNs += System.nanoTime() - t0;
		glyphs++;
	}

	/** 후광 사각형 render 하나(QatGlyph.Glow) */
	public static void glowDraw(long t0) {
		if (t0 == 0L) {
			return;
		}
		glowDrawNs += System.nanoTime() - t0;
		glowQuads++;
	}

	/** 빌더 accept 하나 — qat = 효과 글이라 QAT 가 대신 놓았다 · 아니면 바닐라로 넘긴 것(수만 센다) */
	public static void accept(long t0, boolean qat) {
		if (t0 == 0L) {
			return;
		}
		if (qat) {
			acceptNs += System.nanoTime() - t0;
			accepts++;
		} else {
			vanillaAccepts++;
		}
	}

	/** 후광 준비 — request = 글을 준비할 때 찾기 · 아니면 그릴 때 한 걸음(advance) */
	public static void glowPrep(long t0, boolean request) {
		if (t0 == 0L) {
			return;
		}
		glowPrepNs += System.nanoTime() - t0;
		if (request) {
			glowRequests++;
		} else {
			glowAdvances++;
		}
	}

	public static void glowBaked() {
		if (active) {
			glowBakes++;
		}
	}

	public static void glowReadback() {
		if (active) {
			glowReadbacks++;
		}
	}

	public static void cacheMiss() {
		if (active) {
			cacheMisses++;
		}
	}

	/** 명세 캐시 통째 비우기 — full = 상한을 넘어서 · 아니면 효과 · 설정 세대가 바뀌어서 */
	public static void cacheClear(int size, boolean full) {
		if (!active) {
			return;
		}
		cacheClears++;
		if (full) {
			cacheClearsFull++;
		}
		cacheClearedEntries += size;
		cacheClearMax = Math.max(cacheClearMax, size);
	}

	/** 프레임 경계(Minecraft.renderFrame 머리) — 렌더 스레드 */
	public static void frame() {
		if (!active) {
			return;
		}
		frames++;
		if (mx != null) {
			long now = mx.getThreadAllocatedBytes(Thread.currentThread().threadId());
			if (now < 0) {
				mx = null;
			} else {
				if (allocLast >= 0) {
					allocBytes += now - allocLast;
					allocFrames++;
				}
				allocLast = now;
			}
		}
		checkEnd();
	}

	/** 클라 틱(Minecraft.tick 머리) */
	public static void tick() {
		if (!active) {
			return;
		}
		ticks++;
		checkEnd();
	}

	// -- 명령 -- //

	/**
	 * 재기를 시작한다 — 이미 재는 중이면 false.
	 * @param outDir 표를 쓸 폴더(없으면 만든다)
	 * @param replyTo 끝나면 한 줄 요약을 받는다(명령을 친 본인에게만)
	 */
	public static boolean begin(int seconds, Path outDir, Consumer<String> replyTo) {
		if (active) {
			return false;
		}
		reset();
		if (!mxChecked) {
			mxChecked = true;
			try {
				if (ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean t && t.isThreadAllocatedMemorySupported()) {
					if (!t.isThreadAllocatedMemoryEnabled()) {
						t.setThreadAllocatedMemoryEnabled(true);
					}
					mx = t;
				}
			} catch (Throwable e) {
				mx = null;
			}
		}
		dir = outDir;
		reply = replyTo;
		startNanos = System.nanoTime();
		endNanos = startNanos + seconds * 1_000_000_000L;
		active = true;
		return true;
	}

	static void reset() {
		drawNs = glowDrawNs = acceptNs = glowPrepNs = 0;
		glyphs = glowQuads = accepts = vanillaAccepts = 0;
		glowRequests = glowAdvances = glowBakes = glowReadbacks = 0;
		cacheMisses = cacheClears = cacheClearsFull = cacheClearedEntries = cacheClearMax = 0;
		frames = ticks = allocBytes = allocFrames = 0;
		allocLast = -1;
	}

	private static void checkEnd() {
		if (System.nanoTime() < endNanos) {
			return;
		}
		active = false;
		finish();
	}

	private static void finish() {
		double secs = (System.nanoTime() - startNanos) / 1e9;
		String text = report(secs, mx != null && allocFrames > 0);
		String name = "perf_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
		String where = "(log only)";
		if (dir != null) {
			try {
				Files.createDirectories(dir);
				Files.writeString(dir.resolve(name), text, StandardCharsets.UTF_8);
				where = "qat/perf/" + name;
			} catch (Exception e) {
				QuadaAdvancedText.LOG.error("qat perf: could not write {}", name, e);
			}
		}
		QuadaAdvancedText.LOG.info("[qat perf]\n{}", text);
		if (reply != null) {
			reply.accept("qat perf -> " + where + ", " + summary());
		}
		reply = null;
	}

	/** 채팅 한 줄 요약 */
	static String summary() {
		long f = Math.max(frames, 1);
		return String.format("draw %.3f + accept %.3f + glowPrep %.3f ms/frame, %.0f glyphs/frame, cache clears %d",
			ms(drawNs + glowDrawNs, f), ms(acceptNs, f), ms(glowPrepNs, f), glyphs / (double) f, cacheClears);
	}

	/** 표 — 칸 이름 · 프레임당 · 합 · 뜻 */
	static String report(double secs, boolean alloc) {
		long f = Math.max(frames, 1);
		StringBuilder sb = new StringBuilder();
		sb.append(String.format("qat perf: %.1f s, frames %d (%.1f fps), ticks %d%n", secs, frames, frames / Math.max(secs, 1e-9), ticks));
		sb.append("ms columns are per frame. draw and accept contain glowPrep when it runs inside them (see notes).\n");
		sb.append(String.format("%-14s %12s %14s  %s%n", "column", "per frame", "total", "meaning"));
		row(sb, "draw_ms", ms(drawNs, f), drawNs / 1e6, "QatGlyph.render (effect glyph quads, all passes)");
		row(sb, "glowDraw_ms", ms(glowDrawNs, f), glowDrawNs / 1e6, "glow quad render (QatGlyph.Glow), incl. advance while not baked");
		row(sb, "accept_ms", ms(acceptNs, f), acceptNs / 1e6, "PreparedTextBuilder accept for qat: text (incl. glow request)");
		row(sb, "glowPrep_ms", ms(glowPrepNs, f), glowPrepNs / 1e6, "QatGlowAtlas request + advance (readback, bake)");
		row(sb, "glyphs", glyphs / (double) f, glyphs, "QatGlyph.render calls (outline copies count each)");
		row(sb, "glowQuads", glowQuads / (double) f, glowQuads, "glow quad render calls");
		row(sb, "accepts", accepts / (double) f, accepts, "accept calls on qat: text");
		row(sb, "vanillaAcc", vanillaAccepts / (double) f, vanillaAccepts, "accept calls passed to vanilla (no qat:)");
		row(sb, "glowReq", glowRequests / (double) f, glowRequests, "QatGlowAtlas.request calls");
		row(sb, "glowAdv", glowAdvances / (double) f, glowAdvances, "QatGlowAtlas.advance calls from glow render");
		sb.append(String.format("%-14s %12s %14d  %s%n", "glowBake", "", glowBakes, "glows baked into the atlas"));
		sb.append(String.format("%-14s %12s %14d  %s%n", "glowRead", "", glowReadbacks, "font atlas readbacks issued"));
		sb.append(String.format("%-14s %12s %14d  %s%n", "cacheMiss", "", cacheMisses, "QatResolved spec parses (cache misses)"));
		sb.append(String.format("%-14s %12s %14d  %s%n", "cacheClear", "", cacheClears, "QatResolved cache cleared whole"));
		sb.append(String.format("%-14s %12s %14d  %s%n", "cacheClearFull", "", cacheClearsFull, "  of those: over the 2048 limit (rest: effect/config generation)"));
		sb.append(String.format("%-14s %12s %14d  %s%n", "clearedEntries", "", cacheClearedEntries, "entries dropped by the clears (sum)"));
		sb.append(String.format("%-14s %12s %14d  %s%n", "clearMax", "", cacheClearMax, "largest cache size at a clear"));
		if (alloc) {
			long af = Math.max(allocFrames, 1);
			row(sb, "alloc_KB", allocBytes / 1024.0 / af, allocBytes / 1024.0, "render thread allocation, whole frame (all mods)");
		} else {
			sb.append(String.format("%-14s %12s %14s  %s%n", "alloc_KB", "none", "none", "ThreadMXBean allocation not supported"));
		}
		return sb.toString();
	}

	private static void row(StringBuilder sb, String name, double perFrame, double total, String meaning) {
		sb.append(String.format("%-14s %12.3f %14.1f  %s%n", name, perFrame, total, meaning));
	}

	private static double ms(long nanos, long per) {
		return nanos / 1e6 / per;
	}
}
