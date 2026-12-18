package justfatlard.amethyst_door.gametest;

import justfatlard.amethyst_door.Main;
import justfatlard.amethyst_door.Pocket;
import justfatlard.amethyst_door.PocketVault;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The picture for the readme and the mod page: inside a geode, looking back across the crystal
 * floor at the door in its north wall.
 *
 * <p>The room is shut in amethyst and lit only by its own clusters, so the camera sees it with
 * night vision: the shape of the place is the point, not how dark it is before a torch goes down.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261218L;

	@Override
	public void runTest(ClientGameTestContext context) {
		// Only a picture comes of this, so without -Ppictures its world is not built at all.
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, SEED)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			server.waitFor(s -> PandoricalApi.isAvailable(connection.getServerPlayer()));

			// A door out in the world, opened the way a player opens it.
			server.runOnServer(s -> {
				ServerPlayer player = connection.getServerPlayer();
				ServerLevel overworld = s.overworld();
				BlockPos door = player.blockPosition().east(3);
				overworld.setBlock(door.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				overworld.setBlock(door, Main.AMETHYST_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
				overworld.setBlock(door.above(), Main.AMETHYST_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				player.gameMode.useItemOn(player, overworld, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(door), Direction.WEST, door, false));
				if (!player.level().dimension().equals(Pocket.DIMENSION)) throw new AssertionError("the door did not take the player in");
			});
			context.waitTicks(20);

			Pictures.stage(context, server, Pictures.MORNING);
			server.runCommand("effect give @a minecraft:night_vision infinite 0 true");

			Vec3[] frame = server.computeOnServer(s -> {
				Pocket.Site site = Pocket.siteOf(PocketVault.get(s), connection.getServerPlayer().getUUID());
				Direction back = site.doorSide().getOpposite();
				BlockPos door = site.door();
				BlockPos from = site.centre().relative(back, 4).atY(site.floorY() + 2);
				return new Vec3[] {Vec3.atBottomCenterOf(from), Vec3.atCenterOf(door).add(0, 0.5, 0)};
			});
			// Not Pictures.look: its teleport is the console's, which lands in the overworld.
			Vec3 from = frame[0], at = frame[1];
			double dx = at.x - from.x, dy = at.y - (from.y + 1.62), dz = at.z - from.z;
			float yaw = (float) -Math.toDegrees(Math.atan2(dx, dz));
			float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
			server.runOnServer(s -> connection.getServerPlayer().teleportTo(Pocket.level(s),
				from.x, from.y, from.z, java.util.Set.of(), yaw, pitch, true));
			Pictures.shoot(context, connection, "geode");
		}
	}
}
