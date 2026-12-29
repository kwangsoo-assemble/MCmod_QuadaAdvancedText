package kr.asmbl.qat.fabric;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;

import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

/**
 * 클라 명령 {@code /qat perf [초]} — 기본 10초 · 1 ~ 120. 표는 {@code <게임 폴더>/qat/perf/} 와 로그에 · 채팅에는 한 줄만(친 본인에게만).
 * <p>
 * 서버(Paper 플러그인)에도 {@code /qat test …} 가 있다 — Fabric 클라 명령은 뿌리가 같으면 서버로 넘기지 않으므로
 * {@code perf} 가 아닌 나머지는 통째로 서버에 그대로 보낸다(서버에 플러그인이 없으면 서버가 «모르는 명령» 을 준다).
 * Fabric API(fabric-command-api-v2)가 있을 때만 부른다 — 없어도 모드는 뜬다.
 */
final class QatPerfCommand {

	private QatPerfCommand() {
	}

	/** 끝까지 읽는 글 — {@code perf} 로 시작하면 받지 않는다 */
	private enum ServerRest implements ArgumentType<String> {
		INSTANCE;

		private static final SimpleCommandExceptionType OURS = new SimpleCommandExceptionType(() -> "perf");

		@Override
		public String parse(StringReader reader) throws CommandSyntaxException {
			String rest = reader.getRemaining();
			if (rest.equals("perf") || rest.startsWith("perf ")) {
				throw OURS.createWithContext(reader);
			}
			reader.setCursor(reader.getTotalLength());
			return rest;
		}

		@Override
		public Collection<String> getExamples() {
			return List.of("test");
		}
	}

	static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> dispatcher.register(
			ClientCommands.literal("qat")
				.then(ClientCommands.literal("perf")
					.executes(c -> run(c.getSource(), 10))
					.then(ClientCommands.argument("seconds", IntegerArgumentType.integer(1, 120))
						.executes(c -> run(c.getSource(), IntegerArgumentType.getInteger(c, "seconds")))))
				.then(ClientCommands.argument("server", ServerRest.INSTANCE)
					.suggests((c, b) -> {
						if ("test".startsWith(b.getRemainingLowerCase())) {
							b.suggest("test");
						}
						return b.buildFuture();
					})
					.executes(QatPerfCommand::forward))));
	}

	private static int run(FabricClientCommandSource source, int seconds) {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("qat").resolve("perf");
		if (!QatPerf.begin(seconds, dir, line -> source.sendFeedback(Component.literal(line)))) {
			source.sendError(Component.literal("qat perf: already measuring"));
			return 0;
		}
		source.sendFeedback(Component.literal("qat perf: measuring " + seconds + " s"));
		return 1;
	}

	/** perf 가 아닌 /qat … — 서버 명령으로 그대로 */
	private static int forward(CommandContext<FabricClientCommandSource> c) {
		ClientPacketListener conn = c.getSource().getClient().getConnection();
		if (conn == null) {
			return 0;
		}
		// ⚠ sendCommand 를 쓰지 않는다 — Fabric 명령 API 가 그 안에서 클라 명령을 먼저 돌려 이 함수로 되돌아온다(StackOverflowError)
		conn.send(new ServerboundChatCommandPacket("qat " + StringArgumentType.getString(c, "server")));
		return 1;
	}
}

// ════ 설명 ════
// [ServerRest] 왜: 아무 글이나 받는 인자가 perf 와 나란하면 brigadier 가 접속할 때마다 «Ambiguity between arguments» 를 남긴다.
// [forward] 왜: fabric-command-api-v2 의 ClientPacketListenerMixin 이 sendCommand · sendUnattendedCommand 머리에 걸려
// 클라 디스패처에 «qat …» 를 먼저 맡긴다 — 뿌리 qat 가 클라에도 있으니 greedy 가지가 다시 잡아 forward 를 부르고, 끝없이 돈다(0.1.2 ~ 0.1.3).
// 명령 패킷을 직접 보내면 클라 디스패처를 건너뛴다. 서명할 인자(메시지 인자)가 없는 명령이라 바닐라 sendCommand 도 같은 패킷을 보낸다.
