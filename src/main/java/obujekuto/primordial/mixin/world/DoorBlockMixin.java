package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DoorBlock.class)
public class DoorBlockMixin {
	/** Opening one of a double door (same facing, mirrored hinges) by hand opens the other too. */
	@ModifyReturnValue(method = "useWithoutItem", at = @At("RETURN"))
	private InteractionResult primordial$doubleDoors(InteractionResult result, @Local(argsOnly = true) Level level,
			@Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) Player player) {
		if (level.isClientSide() || !result.consumesAction() || !PrimordialConfig.get().world().doubleDoors()) {
			return result;
		}
		BlockState door = level.getBlockState(pos);
		if (!(door.getBlock() instanceof DoorBlock)) {
			return result;
		}
		Direction facing = door.getValue(DoorBlock.FACING);
		for (Direction side : new Direction[] {facing.getClockWise(), facing.getCounterClockWise()}) {
			BlockPos otherPos = pos.relative(side);
			BlockState other = level.getBlockState(otherPos);
			if (other.getBlock() instanceof DoorBlock otherDoor && otherDoor.type().canOpenByHand()
					&& other.getValue(DoorBlock.FACING) == facing && other.getValue(DoorBlock.HINGE) != door.getValue(DoorBlock.HINGE)
					&& other.getValue(DoorBlock.HALF) == door.getValue(DoorBlock.HALF)) {
				otherDoor.setOpen(player, level, other, otherPos, door.getValue(DoorBlock.OPEN));
			}
		}
		return result;
	}
}
