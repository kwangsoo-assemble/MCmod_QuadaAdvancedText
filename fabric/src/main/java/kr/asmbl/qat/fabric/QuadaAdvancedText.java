package kr.asmbl.qat.fabric;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class QuadaAdvancedText implements ClientModInitializer {

	public static final String MOD_ID = "quada_advanced_text";
	public static final Logger LOG = LoggerFactory.getLogger("QuadaAdvancedText");

	@Override
	public void onInitializeClient() {
		QatConfig.load();
		LOG.info("QuadaAdvancedText ready — {} built-in effects", QatEffects.builtinCount());
	}
}
