package kr.asmbl.qat.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class QuadaAdvancedText implements ClientModInitializer {

	public static final String MOD_ID = "quada_advanced_text";
	public static final Logger LOG = LoggerFactory.getLogger("QuadaAdvancedText");

	@Override
	public void onInitializeClient() {
		QatConfig.load();
		// /qat perf — Fabric API 클라 명령이 있을 때만(없으면 재기만 못 한다)
		if (FabricLoader.getInstance().isModLoaded("fabric-command-api-v2")) {
			QatPerfCommand.register();
		}
		LOG.info("QuadaAdvancedText ready — {} built-in effects", QatEffects.builtinCount());
	}
}
