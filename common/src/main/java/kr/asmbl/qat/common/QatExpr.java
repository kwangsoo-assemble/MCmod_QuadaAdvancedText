package kr.asmbl.qat.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 효과 수식 — 한 번 해석해 나무로 만들고, 글자 × 프레임마다 eval 만 돈다.
 * 변수는 해석할 때 칸 번호로 바꾼다(이름 찾기를 매 프레임 하지 않는다).
 * <p>
 * 문법: 수 · 변수 · 함수 호출 · 단항 - ! · ^(오른쪽 결합) · * / % · + - · 비교(1 / 0) · && || · 조건 ? a : b
 * 대입 · 반복은 없다 — 글자 하나 · 한 프레임에 끝나는 순수 함수만 적는다.
 */
public abstract class QatExpr {

	/** 고정 칸 — 모든 식이 읽는다 */
	public static final int T = 0, I = 1, X = 2, CP = 3, FRAME = 4, FIXED = 5;

	public abstract double eval(double[] v);

	public static final class ParseException extends Exception {
		public ParseException(String msg) {
			super(msg);
		}
	}

	/**
	 * @param src   식
	 * @param slots 이름 → 칸(고정 칸 t i x cp 는 이 함수가 넣는다 · 매개변수 칸은 부르는 쪽이)
	 */
	public static QatExpr compile(String src, Map<String, Integer> slots) throws ParseException {
		Parser p = new Parser(src, slots);
		QatExpr e = p.ternary();
		p.skip();
		if (p.pos < src.length()) {
			throw new ParseException("남은 글자: " + src.substring(p.pos));
		}
		return e;
	}

	/** 결정적 해시 난수 0 ~ 1 — 같은 입력이면 본문 · 그림자 · 테두리 패스가 같은 값 */
	public static double hash(double a, double b) {
		long h = Double.doubleToLongBits(a * 0.618033988749895 + b * 12.9898 + 0.5);
		h ^= (h >>> 33);
		h *= 0xff51afd7ed558ccdL;
		h ^= (h >>> 33);
		h *= 0xc4ceb9fe1a85ec53L;
		h ^= (h >>> 33);
		return (h >>> 11) * 0x1.0p-53;
	}

	/** 1.21.8 rad_text noise 와 같은 꼴의 1차원 값 잡음 0 ~ 1 */
	public static double noise(double x) {
		double i = Math.floor(x);
		double f = x - i;
		double u = f * f * (3.0 - 2.0 * f);
		return hash(i, 7.0) * (1 - u) + hash(i + 1, 7.0) * u;
	}

	// ── 나무 ─────────────────────────────────────────────

	private static final class Num extends QatExpr {
		final double n;

		Num(double n) {
			this.n = n;
		}

		public double eval(double[] v) {
			return n;
		}
	}

	private static final class Var extends QatExpr {
		final int slot;

		Var(int slot) {
			this.slot = slot;
		}

		public double eval(double[] v) {
			return slot < v.length ? v[slot] : 0;
		}
	}

	private interface Op2 {
		double ap(double a, double b);
	}

	private static final class Bin extends QatExpr {
		final QatExpr a, b;
		final Op2 op;

		Bin(QatExpr a, QatExpr b, Op2 op) {
			this.a = a;
			this.b = b;
			this.op = op;
		}

		public double eval(double[] v) {
			return op.ap(a.eval(v), b.eval(v));
		}
	}

	private static final class Cond extends QatExpr {
		final QatExpr c, a, b;

		Cond(QatExpr c, QatExpr a, QatExpr b) {
			this.c = c;
			this.a = a;
			this.b = b;
		}

		public double eval(double[] v) {
			return c.eval(v) != 0 ? a.eval(v) : b.eval(v);
		}
	}

	private interface Fn {
		double ap(double[] args, double[] v);
	}

	private static final class Call extends QatExpr {
		final QatExpr[] args;
		final Fn fn;
		final double[] buf;
		/** 프레임 값을 읽는 함수(rnd) — 미리 셈해 접지 않는다 */
		final boolean dynamic;

		Call(QatExpr[] args, Fn fn, boolean dynamic) {
			this.args = args;
			this.fn = fn;
			this.dynamic = dynamic;
			this.buf = new double[args.length];
		}

		public double eval(double[] v) {
			// buf 는 식마다 하나 — 렌더 스레드에서만 돈다
			for (int k = 0; k < args.length; k++) {
				buf[k] = args[k].eval(v);
			}
			return fn.ap(buf, v);
		}
	}

	// ── 함수 표 ──────────────────────────────────────────

	private record FnDef(int arity, Fn fn) {
	}

	private static FnDef fn(String name, int n) {
		return switch (name) {
			case "sin" -> n == 1 ? new FnDef(1, (a, v) -> Math.sin(a[0])) : null;
			case "cos" -> n == 1 ? new FnDef(1, (a, v) -> Math.cos(a[0])) : null;
			case "tan" -> n == 1 ? new FnDef(1, (a, v) -> Math.tan(a[0])) : null;
			case "abs" -> n == 1 ? new FnDef(1, (a, v) -> Math.abs(a[0])) : null;
			case "sign" -> n == 1 ? new FnDef(1, (a, v) -> Math.signum(a[0])) : null;
			case "floor" -> n == 1 ? new FnDef(1, (a, v) -> Math.floor(a[0])) : null;
			case "ceil" -> n == 1 ? new FnDef(1, (a, v) -> Math.ceil(a[0])) : null;
			case "round" -> n == 1 ? new FnDef(1, (a, v) -> Math.rint(a[0])) : null;
			case "fract" -> n == 1 ? new FnDef(1, (a, v) -> a[0] - Math.floor(a[0])) : null;
			case "sqrt" -> n == 1 ? new FnDef(1, (a, v) -> Math.sqrt(Math.max(0, a[0]))) : null;
			case "exp" -> n == 1 ? new FnDef(1, (a, v) -> Math.exp(Math.min(a[0], 50))) : null;
			case "noise" -> n == 1 ? new FnDef(1, (a, v) -> noise(a[0])) : null;
			// rnd(k) — 50ms 프레임 · 글자 순번 · k 로 정해지는 난수
			case "rnd" -> n == 1 ? new FnDef(1, (a, v) -> hash(v[FRAME] * 131.0 + v[I], a[0])) : null;
			// hash(a, b) — 아무 두 수로 정해지는 난수
			case "hash" -> n == 2 ? new FnDef(2, (a, v) -> hash(a[0], a[1])) : null;
			case "min" -> n == 2 ? new FnDef(2, (a, v) -> Math.min(a[0], a[1])) : null;
			case "max" -> n == 2 ? new FnDef(2, (a, v) -> Math.max(a[0], a[1])) : null;
			case "pow" -> n == 2 ? new FnDef(2, (a, v) -> Math.pow(a[0], a[1])) : null;
			case "atan2" -> n == 2 ? new FnDef(2, (a, v) -> Math.atan2(a[0], a[1])) : null;
			// mod 는 늘 0 이상 — 음수 주파수에서도 범위를 벗어나지 않는다
			case "mod" -> n == 2 ? new FnDef(2, (a, v) -> a[1] == 0 ? 0 : a[0] - a[1] * Math.floor(a[0] / a[1])) : null;
			case "step" -> n == 2 ? new FnDef(2, (a, v) -> a[1] < a[0] ? 0 : 1) : null;
			case "clamp" -> n == 3 ? new FnDef(3, (a, v) -> Math.max(a[1], Math.min(a[2], a[0]))) : null;
			case "mix" -> n == 3 ? new FnDef(3, (a, v) -> a[0] + (a[1] - a[0]) * a[2]) : null;
			case "smoothstep" -> n == 3 ? new FnDef(3, (a, v) -> {
				double w = a[1] - a[0];
				double x = w == 0 ? (a[2] < a[0] ? 0 : 1) : Math.max(0, Math.min(1, (a[2] - a[0]) / w));
				return x * x * (3 - 2 * x);
			}) : null;
			default -> null;
		};
	}

	// ── 파서 ─────────────────────────────────────────────

	private static final class Parser {
		final String s;
		final Map<String, Integer> slots;
		int pos;

		Parser(String s, Map<String, Integer> slots) {
			this.s = s;
			this.slots = slots;
		}

		void skip() {
			while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
				pos++;
			}
		}

		boolean eat(String tok) {
			skip();
			if (s.startsWith(tok, pos)) {
				pos += tok.length();
				return true;
			}
			return false;
		}

		QatExpr ternary() throws ParseException {
			QatExpr c = or();
			if (eat("?")) {
				QatExpr a = ternary();
				if (!eat(":")) {
					throw new ParseException("? 뒤에 : 가 없다");
				}
				QatExpr b = ternary();
				return fold(new Cond(c, a, b));
			}
			return c;
		}

		QatExpr or() throws ParseException {
			QatExpr a = and();
			while (eat("||")) {
				a = fold(new Bin(a, and(), (x, y) -> (x != 0 || y != 0) ? 1 : 0));
			}
			return a;
		}

		QatExpr and() throws ParseException {
			QatExpr a = cmp();
			while (eat("&&")) {
				a = fold(new Bin(a, cmp(), (x, y) -> (x != 0 && y != 0) ? 1 : 0));
			}
			return a;
		}

		QatExpr cmp() throws ParseException {
			QatExpr a = add();
			while (true) {
				if (eat("<=")) {
					a = fold(new Bin(a, add(), (x, y) -> x <= y ? 1 : 0));
				} else if (eat(">=")) {
					a = fold(new Bin(a, add(), (x, y) -> x >= y ? 1 : 0));
				} else if (eat("==")) {
					a = fold(new Bin(a, add(), (x, y) -> x == y ? 1 : 0));
				} else if (eat("!=")) {
					a = fold(new Bin(a, add(), (x, y) -> x != y ? 1 : 0));
				} else if (eat("<")) {
					a = fold(new Bin(a, add(), (x, y) -> x < y ? 1 : 0));
				} else if (eat(">")) {
					a = fold(new Bin(a, add(), (x, y) -> x > y ? 1 : 0));
				} else {
					return a;
				}
			}
		}

		QatExpr add() throws ParseException {
			QatExpr a = mul();
			while (true) {
				if (eat("+")) {
					a = fold(new Bin(a, mul(), Double::sum));
				} else if (eat("-")) {
					a = fold(new Bin(a, mul(), (x, y) -> x - y));
				} else {
					return a;
				}
			}
		}

		QatExpr mul() throws ParseException {
			QatExpr a = unary();
			while (true) {
				if (eat("*")) {
					a = fold(new Bin(a, unary(), (x, y) -> x * y));
				} else if (eat("/")) {
					a = fold(new Bin(a, unary(), (x, y) -> y == 0 ? 0 : x / y));
				} else if (eat("%")) {
					a = fold(new Bin(a, unary(), (x, y) -> y == 0 ? 0 : x - y * Math.floor(x / y)));
				} else {
					return a;
				}
			}
		}

		QatExpr unary() throws ParseException {
			if (eat("-")) {
				return fold(new Bin(new Num(0), unary(), (x, y) -> -y));
			}
			if (eat("+")) {
				return unary();
			}
			if (eat("!")) {
				return fold(new Bin(new Num(0), unary(), (x, y) -> y == 0 ? 1 : 0));
			}
			return power();
		}

		QatExpr power() throws ParseException {
			QatExpr a = atom();
			if (eat("^")) {
				return fold(new Bin(a, unary(), Math::pow));
			}
			return a;
		}

		QatExpr atom() throws ParseException {
			skip();
			if (pos >= s.length()) {
				throw new ParseException("식이 끝났다");
			}
			char c = s.charAt(pos);
			if (c == '(') {
				pos++;
				QatExpr e = ternary();
				if (!eat(")")) {
					throw new ParseException(") 가 없다");
				}
				return e;
			}
			if (Character.isDigit(c) || c == '.') {
				int st = pos;
				while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) {
					pos++;
				}
				if (pos < s.length() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
					int save = pos;
					pos++;
					if (pos < s.length() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) {
						pos++;
					}
					if (pos < s.length() && Character.isDigit(s.charAt(pos))) {
						while (pos < s.length() && Character.isDigit(s.charAt(pos))) {
							pos++;
						}
					} else {
						pos = save;
					}
				}
				try {
					return new Num(Double.parseDouble(s.substring(st, pos)));
				} catch (NumberFormatException e) {
					throw new ParseException("수가 아니다: " + s.substring(st, pos));
				}
			}
			if (Character.isLetter(c) || c == '_') {
				int st = pos;
				while (pos < s.length() && (Character.isLetterOrDigit(s.charAt(pos)) || s.charAt(pos) == '_')) {
					pos++;
				}
				String name = s.substring(st, pos);
				if (eat("(")) {
					List<QatExpr> args = new ArrayList<>();
					if (!eat(")")) {
						do {
							args.add(ternary());
						} while (eat(","));
						if (!eat(")")) {
							throw new ParseException(name + "( 의 ) 가 없다");
						}
					}
					FnDef d = fn(name, args.size());
					if (d == null) {
						throw new ParseException("모르는 함수 또는 인자 수: " + name + "/" + args.size());
					}
					return fold(new Call(args.toArray(new QatExpr[0]), d.fn, name.equals("rnd")));
				}
				switch (name) {
					case "pi":
						return new Num(Math.PI);
					case "tau":
						return new Num(Math.PI * 2);
					case "t":
						return new Var(T);
					case "i":
						return new Var(I);
					case "x":
						return new Var(X);
					case "cp":
						return new Var(CP);
					default:
						break;
				}
				Integer slot = slots.get(name);
				if (slot == null) {
					throw new ParseException("모르는 이름: " + name);
				}
				return new Var(slot);
			}
			throw new ParseException("알 수 없는 글자: " + c);
		}

		/** 변수가 없는 가지는 미리 셈해 수로 접는다 */
		private QatExpr fold(QatExpr e) {
			if (constant(e)) {
				return new Num(e.eval(new double[FIXED]));
			}
			return e;
		}

		private static boolean constant(QatExpr e) {
			if (e instanceof Num) {
				return true;
			}
			if (e instanceof Var) {
				return false;
			}
			if (e instanceof Bin b) {
				return constant(b.a) && constant(b.b);
			}
			if (e instanceof Cond c) {
				return constant(c.c) && constant(c.a) && constant(c.b);
			}
			if (e instanceof Call c) {
				if (c.dynamic) {
					return false;
				}
				for (QatExpr a : c.args) {
					if (!constant(a)) {
						return false;
					}
				}
				return true;
			}
			return false;
		}
	}
}
