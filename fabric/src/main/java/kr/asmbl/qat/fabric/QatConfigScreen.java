package kr.asmbl.qat.fabric;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/** 설정 화면 — Mod Menu 에서 연다 · 바꾸는 즉시 저장 · 반영 */
public final class QatConfigScreen extends Screen {

	private static final List<Integer> RADII = List.of(0, 1, 2, 3, 4, 5, 6);

	private final Screen parent;

	public QatConfigScreen(Screen parent) {
		super(Component.translatable("qat.config.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int w = 220;
		int x = this.width / 2 - w / 2;
		int y = Math.max(40, this.height / 6);
		addRenderableWidget(new StringWidget(0, y - 24, this.width, 9, this.title, this.font));

		addRenderableWidget(CycleButton.builder((QatConfig.Mode m) -> Component.translatable("qat.config.mode." + m.key()), QatConfig.mode)
			.withValues(QatConfig.Mode.values())
			.create(x, y, w, 20, Component.translatable("qat.config.mode"), (b, v) -> {
				QatConfig.mode = v;
				QatConfig.changed();
			}));
		y += 24;
		addRenderableWidget(CycleButton.builder((Integer r) -> Component.literal(String.valueOf(r)), QatConfig.glowMaxRadius)
			.withValues(RADII)
			.create(x, y, w, 20, Component.translatable("qat.config.glowMaxRadius"), (b, v) -> {
				QatConfig.glowMaxRadius = v;
				QatConfig.changed();
			}));
		y += 24;
		addRenderableWidget(CycleButton.onOffBuilder(QatConfig.signGlowFix)
			.create(x, y, w, 20, Component.translatable("qat.config.signGlowFix"), (b, v) -> {
				QatConfig.signGlowFix = v;
				QatConfig.changed();
			}));
		y += 24;
		addRenderableWidget(CycleButton.onOffBuilder(QatConfig.spriteShadowOff)
			.create(x, y, w, 20, Component.translatable("qat.config.spriteShadowOff"), (b, v) -> {
				QatConfig.spriteShadowOff = v;
				QatConfig.changed();
			}));
		y += 24;
		addRenderableWidget(CycleButton.onOffBuilder(QatConfig.spriteSize)
			.create(x, y, w, 20, Component.translatable("qat.config.spriteSize"), (b, v) -> {
				QatConfig.spriteSize = v;
				QatConfig.changed();
			}));
		y += 24;
		addRenderableWidget(CycleButton.onOffBuilder(QatConfig.logUnknown)
			.create(x, y, w, 20, Component.translatable("qat.config.logUnknown"), (b, v) -> {
				QatConfig.logUnknown = v;
				QatConfig.changed();
			}));
		y += 32;
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(x, y, w, 20).build());
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
