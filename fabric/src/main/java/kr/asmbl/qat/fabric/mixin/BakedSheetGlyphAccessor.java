package kr.asmbl.qat.fabric.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 띠 그리기에 쓰는 글리프 사각형 — UV 와 글자 칸 안의 가장자리(바닐라 renderChar 가 쓰는 값) */
@Mixin(BakedSheetGlyph.class)
public interface BakedSheetGlyphAccessor {

	@Accessor("u0")
	float qat$u0();

	@Accessor("u1")
	float qat$u1();

	@Accessor("v0")
	float qat$v0();

	@Accessor("v1")
	float qat$v1();

	@Accessor("left")
	float qat$left();

	@Accessor("right")
	float qat$right();

	@Accessor("up")
	float qat$up();

	@Accessor("down")
	float qat$down();

	/** 글자가 든 글꼴 아틀라스 — 도트 셈이 실제 크기를 읽는다 */
	@Accessor("textureView")
	GpuTextureView qat$textureView();
}
