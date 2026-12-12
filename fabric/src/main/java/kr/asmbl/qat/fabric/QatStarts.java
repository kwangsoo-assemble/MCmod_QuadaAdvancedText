package kr.asmbl.qat.fabric;

import com.google.common.collect.MapMaker;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import kr.asmbl.qat.common.QatReveal;

import java.util.concurrent.ConcurrentMap;

/**
 * 타자기 · 난독화 풀기의 시작 시각 — 받은 insertion 문자열 «객체» 를 열쇠로 한다(brief 2절).
 * 패킷마다 새 문자열 객체가 생기고(서버가 다시 보내면 처음부터), 같은 글을 다시 그릴 때는 같은 객체를 쓴다(채팅을 다시 열어도 이어 감).
 * 약한 열쇠라 글이 사라지면 표에서도 빠진다.
 */
public final class QatStarts {

	/** 한 글의 상태 — 처음 그린 초 · 지난 프레임까지 본 몫 · 글자 수(loop · 오른쪽부터 차례에 쓴다) */
	public static final class State {
		public final double t0;
		public float units;
		public int count;

		State(double t0) {
			this.t0 = t0;
		}
	}

	// ⚠ MapMaker.weakKeys() 는 열쇠를 동일성(==)으로 비교한다 — WeakHashMap(equals)으로 바꾸면 같은 글을 다시 보내도 이어 간다
	private static final ConcurrentMap<String, State> MAP = new MapMaker().weakKeys().makeMap();

	private QatStarts() {
	}

	public static State of(String insertion, double now) {
		return MAP.computeIfAbsent(insertion, k -> new State(now));
	}

	/** 글 하나를 준비하는 동안(빌더 하나) 효과 글 안에서 센 차례 · 몫 — 글자 자리(pos)마다 한 번만 센다 */
	public static final class Run {
		private final Int2ObjectOpenHashMap<float[]> at = new Int2ObjectOpenHashMap<>();
		private int count;
		private float units;
	}

	/**
	 * 이 글자의 {효과 글 안 차례, 앞 글자까지 쌓인 몫}.
	 * 빛나는 표지판 테두리는 같은 빌더로 같은 글을 8번 지난다 — 이미 센 자리는 처음 값을 돌려준다(차례로 세면 벌마다 어긋난다).
	 */
	public static float[] slot(Run run, State st, int pos, int cp, boolean pause) {
		float[] v = run.at.get(pos);
		if (v == null) {
			v = new float[]{run.count++, run.units};
			run.units += QatReveal.cost(cp, pause);
			run.at.put(pos, v);
			st.count = Math.max(st.count, run.count);
			st.units = Math.max(st.units, run.units);
		}
		return v;
	}
}
