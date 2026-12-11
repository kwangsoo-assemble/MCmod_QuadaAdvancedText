package kr.asmbl.qat.fabric.mixin;

import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** insertion 필드를 그대로 — getInsertion() 은 StyleInsertionMixin 이 효과 부분을 떼어 낸다 */
@Mixin(Style.class)
public interface StyleAccessor {

	@Accessor("insertion")
	String qat$insertion();
}
