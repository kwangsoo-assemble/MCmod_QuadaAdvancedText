package kr.asmbl.qat.paper;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * QuadaAdvancedText 서버 쪽 — QAT 태그를 ServicesManager 에 TagResolver 로 올린다(CH 포크가 컴파일 의존 없이 찾는다)
 * · 시험 명령 /qat test [-a] &lt;글&gt;.
 */
public final class QatPlugin extends JavaPlugin {

	@Override
	public void onEnable() {
		getServer().getServicesManager().register(TagResolver.class, QatTags.resolver(), this, ServicePriority.Normal);
		PluginCommand cmd = getCommand("qat");
		if (cmd != null) {
			cmd.setExecutor(this);
			cmd.setTabCompleter(this);
		}
		getLogger().info("QuadaAdvancedText enabled — MiniMessage tags registered as a TagResolver service");
	}

	@Override
	public void onDisable() {
		getServer().getServicesManager().unregisterAll(this);
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length < 2 || !args[0].equalsIgnoreCase("test")) {
			return false;
		}
		boolean amp = args[1].equals("-a");
		String text = String.join(" ", Arrays.copyOfRange(args, amp ? 2 : 1, args.length));
		Component c = QatText.parse(text, amp);
		// 확인은 화면이 아니라 서버 콘솔로 — 받은 글 · 만든 JSON
		getLogger().info("qat test by " + sender.getName() + ": " + text);
		getLogger().info("  json: " + GsonComponentSerializer.gson().serialize(c));
		if (sender instanceof Player p) {
			p.sendMessage(c);
			p.sendActionBar(c);
			p.showTitle(Title.title(c, Component.empty(),
				Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(3), Duration.ofMillis(500))));
		}
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			return List.of("test");
		}
		if (args.length == 2 && args[0].equalsIgnoreCase("test")) {
			return List.of("-a", "<effect:wave>", "<dye:rainbow>", "<shadow_type:outline>", "<scale:2>");
		}
		return List.of();
	}
}
