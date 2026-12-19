package kr.asmbl.qat.fabric.mixin;

import kr.asmbl.qat.fabric.QatEffectLoader;
import kr.asmbl.qat.fabric.QatSpriteSize;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 클라 리소스 관리자가 만들어질 때 효과 · 스프라이트 크기 로더를 다시 불러오기 목록에 넣는다(Fabric API 없이) */
@Mixin(ReloadableResourceManager.class)
public abstract class ResourceManagerMixin {

	@Inject(method = "<init>", at = @At("RETURN"))
	private void qat$registerEffects(PackType type, CallbackInfo ci) {
		if (type == PackType.CLIENT_RESOURCES) {
			((ReloadableResourceManager) (Object) this).registerReloadListener(QatEffectLoader.INSTANCE);
			((ReloadableResourceManager) (Object) this).registerReloadListener(QatSpriteSize.INSTANCE);
		}
	}
}
