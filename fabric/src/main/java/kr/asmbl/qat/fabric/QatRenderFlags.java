package kr.asmbl.qat.fabric;

/** 믹스인끼리 나누는 렌더 스레드 표시 — 믹스인 클래스는 서로 직접 참조할 수 없다 */
public final class QatRenderFlags {

	/** 텍스트 디스플레이가 글을 내는 중(TextDisplayRendererMixin) */
	public static boolean textDisplay;

	private QatRenderFlags() {
	}
}
