package kr.asmbl.qat.fabric.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 스프라이트 원본 그림 — 글 스프라이트 전진폭을 비트맵 폰트처럼 불투명 열로 셀 때(QatSpriteSize) */
@Mixin(SpriteContents.class)
public interface SpriteContentsAccessor {

	@Accessor("originalImage")
	NativeImage qat$originalImage();
}
