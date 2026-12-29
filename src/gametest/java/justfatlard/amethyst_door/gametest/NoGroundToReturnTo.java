package justfatlard.amethyst_door.gametest;

import justfatlard.amethyst_door.AmethystDoorBlock;
import justfatlard.amethyst_door.Main;
import justfatlard.amethyst_door.PocketVault;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The ground somebody left from goes while they are in their geode: they come back onto what there is, and never into the void. */
public final class NoGroundToReturnTo implements FabricClientGameTest {
	/** Past the ten seconds it waits for a ship. */
	private static final int LONG_ENOUGH = 230;

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Main.MOD_ID, session -> {
			BlockPos spot = Trip.VOID;
			session.onServer(server -> session.player().setGameMode(GameType.SURVIVAL));
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel end = server.getLevel(Level.END);
				end.getChunkAt(spot);
				for (int y = end.getMinY(); y <= spot.getY() + 3; y++) Trip.check(end.getBlockState(spot.atY(y)).isAir(), "the test's void is not empty at " + y);
				PocketVault.get(server).plotFor(player.getUUID());
				ground(end, spot, true);
				Trip.put(player, end, Vec3.atBottomCenterOf(spot));
				Trip.check(AmethystDoorBlock.visit(player), "the trip from solid ground was refused");
				Trip.leave(player);
				Trip.check(player.level() == end && player.position().distanceTo(Vec3.atBottomCenterOf(spot)) < 0.01, "off solid ground the door led to " + player.position());
				Trip.check(!player.isNoGravity(), "somebody back on solid ground was held");
				// Ground some way below, once no ship comes.
				Trip.check(AmethystDoorBlock.visit(player), "the second trip was refused");
				ground(end, spot, false);
				ground(end, spot.below(30), true);
				Trip.leave(player);
			});
			context.waitTicks(LONG_ENOUGH);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel end = server.getLevel(Level.END);
				Trip.check(player.level() == end && Math.abs(player.getY() - (spot.getY() - 30)) < 0.01, "with ground 30 below the door led to " + player.position() + " and not onto it");
				Trip.check(!player.isNoGravity(), "set down below and still held");
				ground(end, spot, true);
				Trip.put(player, end, Vec3.atBottomCenterOf(spot));
				Trip.check(AmethystDoorBlock.visit(player), "the third trip was refused");
				ground(end, spot, false);
				ground(end, spot.below(30), false);
				Trip.leave(player);
			});
			context.waitTicks(LONG_ENOUGH);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				Trip.check(player.isAlive() && player.level() == server.overworld(), "over the void with no ground the door led to " + player.position() + " in " + player.level().dimension());
				Trip.check(!player.isNoGravity(), "at spawn and still held");
			});
			System.out.println("[amethyst-door test] PASSED NoGroundToReturnTo");
		});
	}

	private static void ground(ServerLevel level, BlockPos feet, boolean there) {
		level.setBlockAndUpdate(feet.below(), (there ? Blocks.STONE : Blocks.AIR).defaultBlockState());
	}
}
