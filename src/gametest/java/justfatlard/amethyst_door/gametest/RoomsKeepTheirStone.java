package justfatlard.amethyst_door.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * What an owner builds in their room of amethyst, calcite or basalt is still there when the geode
 * is cut again: to put its door back, and to grow it closer onto a neighbour's, whose own room
 * keeps every block of its building too.
 */
public final class RoomsKeepTheirStone implements FabricClientGameTest {
	private static final List<Block> BUILT = List.of(Blocks.AMETHYST_BLOCK, Blocks.CALCITE, Blocks.SMOOTH_BASALT);

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Main.MOD_ID, session -> {
			session.onServer(server -> Trip.in(session.player()));
			// Their game has to be in the geode before the server takes a break from it.
			context.waitTicks(60);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel pocket = player.level();
				Pocket.Site site = Pocket.siteOf(PocketVault.get(server), player.getUUID());
				furnish(pocket, site.centre());
				pocket.setBlock(site.door(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				pocket.setBlock(site.door().above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				AmethystDoorBlock.rescue(pocket, player);
				Trip.check(Pocket.hasDoor(pocket, site), "the way out was not put back");
				furnished(pocket, site.centre(), "after the door was put back");

				// A geode on a neighbour's plot, too far out to open into theirs, which is what an op regrows.
				PocketVault vault = PocketVault.get(server);
				UUID neighbour = UUID.randomUUID();
				int plot = vault.plotFor(neighbour);
				vault.settle(player.getUUID(), plot, new BlockPos(40, 0, 0), Direction.EAST);
				AmethystDoorBlock.rescue(pocket, player);
			});
			context.waitTicks(40);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel pocket = player.level();
				PocketVault vault = PocketVault.get(server);
				Pocket.Site was = Pocket.siteOf(vault, player.getUUID());
				Pocket.Site other = Pocket.clusterOf(vault, player.getUUID()).stream()
					.filter(site -> !site.owner().equals(player.getUUID())).findFirst().orElseThrow();
				furnish(pocket, was.centre());
				// Two rooms share a lens seven to eight blocks from the middle of each and within two of its height, so
				// a ring as thick as that all the way round meets the other's whichever way it grows in.
				int[] laid = new int[2];
				for (BlockPos at : BlockPos.betweenClosed(was.centre().offset(-9, -2, -9), was.centre().offset(9, 2, 9))) {
					if (!was.insideHollow(at) || at.atY(was.centre().getY()).closerThan(was.centre(), 5) || at.closerThan(was.arrival(), 2)) continue;
					boolean chest = (at.getX() + at.getY() + at.getZ() & 1) == 0;
					pocket.setBlock(at, (chest ? Blocks.CHEST : Blocks.GLASS).defaultBlockState(), Block.UPDATE_CLIENTS);
					if (chest) ((ChestBlockEntity) pocket.getBlockEntity(at)).setItem(0, new ItemStack(Items.EMERALD));
					laid[chest ? 0 : 1]++;
				}
				// Full to the walls, so whichever way the other grows in, it meets something built.
				List<BlockPos> full = new ArrayList<>();
				for (BlockPos at : BlockPos.betweenClosed(other.centre().offset(-9, -9, -9), other.centre().offset(9, 9, 9))) {
					// The stone over a way out is its frame, and is laid again with it.
					if (!other.insideHollow(at) || at.equals(other.door().above(2))) continue;
					pocket.setBlock(at, Blocks.CALCITE.defaultBlockState(), Block.UPDATE_CLIENTS);
					full.add(at.immutable());
				}

				server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "geode regrow " + player.getGameProfile().name());
				Pocket.Site now = Pocket.siteOf(vault, player.getUUID());
				Trip.check(!now.centre().equals(was.centre()), "the geode was not regrown");
				furnished(pocket, now.centre(), "after the geode was regrown");
				long gone = full.stream().filter(at -> !pocket.getBlockState(at).is(Blocks.CALCITE)).count();
				Trip.check(gone == 0, gone + " blocks of the neighbour's calcite are gone after a geode grew into theirs");
				Trip.check(Pocket.hasDoor(pocket, now), "the regrown geode has no way out");

				int chests = 0, glass = 0, emeralds = 0, barrels = 0;
				for (BlockPos at : BlockPos.betweenClosed(now.centre().offset(-9, -9, -9), now.centre().offset(9, 9, 9))) {
					if (!now.insideHollow(at)) continue;
					BlockState state = pocket.getBlockState(at);
					if (state.is(Blocks.CHEST) && !at.equals(now.centre().above(3))) chests++;
					if (state.is(Blocks.GLASS)) glass++;
					if (state.is(Blocks.BARREL)) barrels++;
					if (!(pocket.getBlockEntity(at) instanceof Container held)) continue;
					chests += held.countItem(Items.CHEST);
					glass += held.countItem(Items.GLASS);
					emeralds += held.countItem(Items.EMERALD);
				}
				String after = chests + " chests, " + glass + " glass and " + emeralds + " emeralds of " + laid[0] + ", " + laid[1] + " and " + laid[0];
				Trip.check(chests == laid[0] && glass == laid[1] && emeralds == laid[0], "after the geode was regrown there are " + after);
				List<String> fallen = pocket.getEntitiesOfClass(ItemEntity.class, new AABB(now.centre()).inflate(40)).stream()
					.map(item -> item.getItem() + " at " + item.blockPosition().subtract(now.centre())).toList();
				Trip.check(fallen.isEmpty(), "on the floor when the geode was regrown: " + fallen);
				Trip.check(barrels > 0, "nothing of theirs met the neighbour's building: the scene is wrong");
				System.out.println("[amethyst-door test] " + barrels + " barrels, " + after);
			});
			System.out.println("[amethyst-door test] PASSED RoomsKeepTheirStone");
		});
	}

	private static void furnish(ServerLevel pocket, BlockPos centre) {
		for (int i = 0; i < BUILT.size(); i++) pocket.setBlock(centre.above(i), BUILT.get(i).defaultBlockState(), Block.UPDATE_CLIENTS);
		pocket.setBlock(centre.above(3), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
		((ChestBlockEntity) pocket.getBlockEntity(centre.above(3))).setItem(0, new ItemStack(Items.DIAMOND, 7));
	}

	private static void furnished(ServerLevel pocket, BlockPos centre, String when) {
		for (int i = 0; i < BUILT.size(); i++) {
			Trip.check(pocket.getBlockState(centre.above(i)).is(BUILT.get(i)), "the owner's " + BUILT.get(i) + " is " + pocket.getBlockState(centre.above(i)) + " " + when);
		}
		Trip.check(pocket.getBlockEntity(centre.above(3)) instanceof ChestBlockEntity chest && chest.getItem(0).getCount() == 7,
			"the owner's chest is not whole " + when);
	}
}
