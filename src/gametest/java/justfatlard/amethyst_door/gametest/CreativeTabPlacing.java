package justfatlard.amethyst_door.gametest;

import justfatlard.amethyst_door.Main;
import justfatlard.pandorical.gametest.CreativePlacing;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;

/**
 * The amethyst door sits in Building Blocks straight after the amethyst block, the way vanilla
 * keeps each door with its material, and the mod has no creative tab of its own.
 */
public final class CreativeTabPlacing implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Main.MOD_ID, session -> CreativePlacing.check(session, Main.MOD_ID)
			.after(CreativeModeTabs.BUILDING_BLOCKS, Items.AMETHYST_BLOCK, Main.AMETHYST_DOOR_ITEM)
			.verify());
		System.out.println("[amethyst-door test] PASSED CreativeTabPlacing");
	}
}
