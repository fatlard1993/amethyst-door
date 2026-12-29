package justfatlard.amethyst_door;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

/**
 * Big Boats' ships in port, where a deck is the world's own blocks and only the ship knows they are
 * hers. Reached by name, so neither mod needs the other to be built or to run.
 */
final class MooredShips {
	private MooredShips() {}

	private record Asked(Class<?> ship, Method docked, Method blocks) {}

	private static final @Nullable Asked ASKED = find();

	private static @Nullable Asked find() {
		if (!FabricLoader.getInstance().isModLoaded("big-boats-justfatlard")) return null;
		try {
			Class<?> ship = Class.forName("justfatlard.big_boats.ship.MultiBlockShipEntity");
			return new Asked(ship, ship.getMethod("isDocked"), ship.getMethod("getDockedBlockPositions"));
		} catch (ReflectiveOperationException e) {
			LoggerFactory.getLogger(Main.MOD_ID).warn("Big Boats has changed: whoever leaves from a moored ship comes back to where she was moored", e);
			return null;
		}
	}

	/** The moored ship whose own block holds up feet at this spot, and not a quay or a plank laid over her. */
	static @Nullable Entity under(ServerLevel level, Vec3 feet, double reach) {
		if (ASKED == null) return null;
		Set<BlockPos> holding = holding(level, feet);
		if (holding.isEmpty()) return null;
		for (Entity ship : level.getEntities((Entity) null, new AABB(feet, feet).inflate(reach), ASKED.ship::isInstance)) {
			try {
				if (!(boolean) ASKED.docked.invoke(ship)) continue;
				for (Object hers : (Collection<?>) ASKED.blocks.invoke(ship)) if (holding.contains(hers)) return ship;
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("could not ask a ship what she is made of", e);
			}
		}
		return null;
	}

	/** The topmost solid blocks under these feet, as far down as somebody mid-jump is above them. */
	private static Set<BlockPos> holding(ServerLevel level, Vec3 feet) {
		Set<BlockPos> found = new HashSet<>();
		for (int y = (int) Math.floor(feet.y); y >= (int) Math.floor(feet.y - 1.5) && found.isEmpty(); y--) {
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(feet.x - 0.3, y, feet.z - 0.3), BlockPos.containing(feet.x + 0.3, y, feet.z + 0.3))) {
				if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) found.add(pos.immutable());
			}
		}
		return found;
	}
}
