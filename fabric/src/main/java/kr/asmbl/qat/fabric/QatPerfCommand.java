package kr.asmbl.qat.fabric;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;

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

	static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> dispatcher.register(
			ClientCommands.literal("qat")
				.then(ClientCommands.literal("perf")
					.executes(c -> run(c.getSource(), 10))
					.then(ClientCommands.argument("seconds", IntegerArgumentType.integer(1, 120))
						.executes(c -> run(c.getSource(), IntegerArgumentType.getInteger(c, "seconds")))))
				.then(ClientCommands.argument("server", StringArgumentType.greedyString())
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
		conn.sendCommand("qat " + StringArgumentType.getString(c, "server"));
		return 1;
	}
}
