package justfatlard.amethyst_door.gametest;

import java.util.HashMap;
import java.util.Map;

import justfatlard.amethyst_door.Main;
import justfatlard.amethyst_door.Pocket;
import justfatlard.amethyst_door.PocketVault;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A geode's shell, floor and way out outlast an explosion in the room, which takes what is in it, and no piston moves them. */
public final class ShellHolds implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Main.MOD_ID, session -> {
			session.onServer(server -> Trip.in(session.player()));
			// Their game has to be in the geode before the server takes a break from it.
			context.waitTicks(60);
			session.onServer(server -> {
				ServerLevel pocket = session.player().level();
				Pocket.Site site = Pocket.siteOf(PocketVault.get(server), session.player().getUUID());
				Map<BlockPos, BlockState> shell = new HashMap<>();
				for (BlockPos at : BlockPos.betweenClosed(site.centre().offset(-13, -13, -13), site.centre().offset(13, 13, 13))) {
					if (!site.insideHollow(at) && !pocket.getBlockState(at).isAir()) shell.put(at.immutable(), pocket.getBlockState(at));
				}
				BlockPos room = site.centre().above(2);
				pocket.setBlock(room, Blocks.AMETHYST_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
				Trip.check(PistonBaseBlock.isPushable(pocket.getBlockState(room), pocket, room, Direction.UP, false, Direction.UP), "a piston cannot move the owner's own amethyst");
				BlockPos floor = new BlockPos(site.centre().getX(), site.floorY(), site.centre().getZ());
				Trip.check(!PistonBaseBlock.isPushable(pocket.getBlockState(floor), pocket, floor, Direction.UP, false, Direction.UP), "a piston can pull up the floor");

				for (BlockPos blast : new BlockPos[] {site.centre(), site.door().relative(site.doorSide().getOpposite()), floor.above()}) {
					pocket.explode(null, blast.getX() + 0.5, blast.getY() + 0.5, blast.getZ() + 0.5, 8F, Level.ExplosionInteraction.TNT);
				}
				Trip.check(pocket.getBlockState(room).isAir(), "the blast took nothing in the room, so it shows nothing");
				long gone = shell.entrySet().stream().filter(was -> !pocket.getBlockState(was.getKey()).is(was.getValue().getBlock())).count();
				Trip.check(gone == 0, "an explosion in the room took " + gone + " blocks of the shell, the floor and the way out");
			});
			System.out.println("[amethyst-door test] PASSED ShellHolds");
		});
	}
}
