package justfatlard.amethyst_door.gametest;

import justfatlard.amethyst_door.AmethystDoorBlock;
import justfatlard.amethyst_door.Main;
import justfatlard.amethyst_door.Pocket;
import justfatlard.amethyst_door.PocketVault;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * An amethyst door does not open from a world that holds the player's own things aside (an arena,
 * the classroom, the workshop, a dream), nor for a player held short of play: they stay where they
 * are and no doorstep is written down. Out in an ordinary world it still takes them in.
 */
public final class HeldWorldDoor implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Main.MOD_ID, session -> {
			session.command("gamemode survival");
			// From a held world: the door, and the trip another mod offers.
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel held = server.getLevel(TestRealms.HELD);
				check(held != null, "the held stand-in world is not loaded");
				BlockPos door = new BlockPos(2, held.getMinY() + 4, 0);
				placeDoor(held, door);
				player.teleportTo(held, 0.5, door.getY(), 0.5, Set.of(), 0, 0, true);
				open(player, held, door);
				check(player.level().dimension().equals(TestRealms.HELD), "the door took the player out of a held world");
				check(!PocketVault.get(server).hasPlot(player.getUUID()), "a refused door handed out a geode");
				check(PocketVault.get(server).doorstepOf(player.getUUID()) == null, "a refused door wrote down a doorstep");
			});
			// Held short of play, in an ordinary world.
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel overworld = server.overworld();
				BlockPos door = player.blockPosition().east(3);
				placeDoor(overworld, door);
				player.teleportTo(overworld, door.getX() - 1.5, door.getY(), door.getZ() + 0.5, Set.of(), 0, 0, true);
				TestRealms.PENNED.add(player.getUUID());
				try {
					open(player, overworld, door);
				} finally {
					TestRealms.PENNED.remove(player.getUUID());
				}
				check(!player.level().dimension().equals(Pocket.DIMENSION), "the door opened for a player held short of play");
				// And free, the same door takes them in.
				open(player, overworld, door);
				check(player.level().dimension().equals(Pocket.DIMENSION), "the door did not take a free player in from an ordinary world");
				check(!AmethystDoorBlock.visit(player), "a visit from inside the geodes went ahead");
			});
			System.out.println("[amethyst-door test] PASSED HeldWorldDoor");
		});
	}

	private static void placeDoor(ServerLevel level, BlockPos at) {
		level.setBlock(at.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(at, Main.AMETHYST_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
		level.setBlock(at.above(), Main.AMETHYST_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
	}

	private static void open(ServerPlayer player, ServerLevel level, BlockPos door) {
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(door), Direction.WEST, door, false));
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
