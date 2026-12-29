package justfatlard.amethyst_door.gametest;

import justfatlard.amethyst_door.AmethystDoorBlock;
import justfatlard.amethyst_door.Pocket;
import justfatlard.amethyst_door.PocketVault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** What the tests of the way out share. */
final class Trip {
	private Trip() {}

	/** Between the End's middle island and its outer ones, where there is nothing at all. */
	static final BlockPos VOID = new BlockPos(400, 80, 400);

	static void put(ServerPlayer player, ServerLevel level, Vec3 at) {
		player.teleportTo(level, at.x, at.y, at.z, Set.of(), 0, 0, true);
	}

	/** Into a geode of their own, given to them if they had none yet. */
	static void in(ServerPlayer player) {
		PocketVault.get(player.level().getServer()).plotFor(player.getUUID());
		check(AmethystDoorBlock.visit(player), "the trip in was refused");
	}

	/** A right-click on the door inside their own geode. */
	static void leave(ServerPlayer player) {
		ServerLevel pocket = player.level();
		check(pocket.dimension().equals(Pocket.DIMENSION), "not in the geode to leave it");
		BlockPos door = Pocket.siteOf(PocketVault.get(pocket.getServer()), player.getUUID()).door();
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.gameMode.useItemOn(player, pocket, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(door), Direction.SOUTH, door, false));
	}

	static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
