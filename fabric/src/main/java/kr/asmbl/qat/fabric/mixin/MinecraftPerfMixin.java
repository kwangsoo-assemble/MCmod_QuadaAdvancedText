package kr.asmbl.qat.fabric.mixin;

import kr.asmbl.qat.fabric.QatPerf;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@code /qat perf} 의 프레임 · 틱 경계 — 재지 않을 때는 깃발 한 번 보기뿐.
 * 못 붙어도 모드는 뜬다(require = 0) — 그때 그 칸이 0 이고, 끝내기는 붙은 쪽이 한다.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftPerfMixin {

	@Inject(method = "renderFrame", at = @At("HEAD"), require = 0)
	private void qat$frame(boolean advanceGameTime, CallbackInfo ci) {
		if (QatPerf.active) {
			QatPerf.frame();
		}
	}

	@Inject(method = "tick", at = @At("HEAD"), require = 0)
	private void qat$tick(CallbackInfo ci) {
		if (QatPerf.active) {
			QatPerf.tick();
		}
	}
}
