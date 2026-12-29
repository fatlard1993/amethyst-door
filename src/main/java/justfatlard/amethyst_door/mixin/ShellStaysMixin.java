package justfatlard.amethyst_door.mixin;

import justfatlard.amethyst_door.Pocket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A piston in a geode neither pushes nor pulls its shell, its floor or its way out. */
@Mixin(PistonBaseBlock.class)
abstract class ShellStaysMixin {
	@Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
	private static void amethystDoor$shellStays(BlockState state, Level level, BlockPos pos, Direction direction,
			boolean allowDestroyable, Direction connectionDirection, CallbackInfoReturnable<Boolean> cir) {
		if (level instanceof ServerLevel server && Pocket.isKept(server, pos)) cir.setReturnValue(false);
	}
}
