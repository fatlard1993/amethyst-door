package justfatlard.amethyst_door.gametest;

import justfatlard.amethyst_door.AmethystDoorBlock;
import justfatlard.amethyst_door.Main;
import justfatlard.amethyst_door.Pocket;
import justfatlard.amethyst_door.PocketVault;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/** An amethyst door hung inside a geode comes down again by either half and is handed back; the way out never does. */
public final class DoorsHungInside implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Main.MOD_ID, session -> {
			session.onServer(server -> {
				ServerPlayer player = session.player();
				player.setGameMode(GameType.SURVIVAL);
				PocketVault vault = PocketVault.get(server);
				vault.plotFor(player.getUUID());
				Trip.check(AmethystDoorBlock.visit(player), "the trip in was refused");
			});
			// Their game has to be in the geode before the server takes a break from it.
			context.waitTicks(60);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel pocket = player.level();
				Pocket.Site site = Pocket.siteOf(PocketVault.get(server), player.getUUID());
				BlockPos hung = site.arrival().relative(site.doorSide().getOpposite(), 2);
				for (BlockPos struck : new BlockPos[] {hung, hung.above()}) {
					BlockState lower = Main.AMETHYST_DOOR.defaultBlockState();
					pocket.setBlock(hung, lower, Block.UPDATE_CLIENTS);
					pocket.setBlock(hung.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
					String which = struck.equals(hung) ? "lower" : "upper";
					Trip.check(player.gameMode.destroyBlock(struck), "a door hung inside does not break by its " + which + " half");
					Trip.check(pocket.getBlockState(hung).isAir() && pocket.getBlockState(hung.above()).isAir(), "half of the hung door was left standing");
				}
				var dropped = pocket.getEntitiesOfClass(ItemEntity.class, new AABB(hung).inflate(3), item -> item.getItem().is(Main.AMETHYST_DOOR.asItem()));
				Trip.check(dropped.stream().mapToInt(item -> item.getItem().getCount()).sum() == 2, "the hung doors were not handed back");

				for (BlockPos half : new BlockPos[] {site.door(), site.door().above()}) {
					player.gameMode.destroyBlock(half);
					Trip.check(Pocket.hasDoor(pocket, site) && !pocket.getBlockState(half).isAir(), "the way out was broken");
				}
				player.gameMode.destroyBlock(site.door().below());
				Trip.check(!pocket.getBlockState(site.door().below()).is(Blocks.AIR), "the sill under the way out was broken");
			});
			System.out.println("[amethyst-door test] PASSED DoorsHungInside");
		});
	}
}
