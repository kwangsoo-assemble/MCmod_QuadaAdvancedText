package kr.asmbl.qat.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Mod Menu 진입 — Mod Menu 가 없으면 이 클래스는 불리지 않는다(entrypoint 「modmenu」) */
public final class QatModMenu implements ModMenuApi {

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return QatConfigScreen::new;
	}
}
