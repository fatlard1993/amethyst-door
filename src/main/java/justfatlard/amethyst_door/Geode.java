package justfatlard.amethyst_door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Set;

/**
 * Cutting a cluster of geodes, once, or again.
 *
 * <p>Layered the way a real one is, outside in: basalt skin, calcite rind, then the amethyst you
 * actually see from inside. A floor is cut across the bottom third of each, because a sphere is a
 * lovely shape to look at and an awful one to put a chest on.
 *
 * <p>The whole cluster is cut together, because its geodes grow into one another: a block is
 * hollow if it is above the floor inside any of them, floor if it is inside any of them below
 * that, and shell if it is inside any skin and neither of those. Cut one at a time, each would
 * wall the others up. Cutting again is safe: shell and floor are rewritten to what they should
 * be, and anything an owner built in a hollow stays, amethyst and calcite too - only stone where
 * shell stood before, and a new neighbour has opened a window into a room, is cleared.
 */
public final class Geode {
	private Geode() {}

	/** Roughly one in this many amethyst blocks comes up budding, for the look and the drops. */
	private static final int BUDDING_IN = 14;

	/** What the cutter lays, and so what it may take back when a hollow grows over it. */
	private static final Set<Block> STONE = Set.of(
		Blocks.SMOOTH_BASALT, Blocks.CALCITE, Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST,
		Blocks.SMALL_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.LARGE_AMETHYST_BUD, Blocks.AMETHYST_CLUSTER);

	/** Whether this is stone the cutter lays, as against something an owner put there. */
	static boolean laid(BlockState state) {
		return STONE.contains(state.getBlock());
	}

	/**
	 * Cut every geode of this cluster, doors and all.
	 *
	 * @param before the cluster as it stood when this ground was last cut: stone in what was a room
	 *     then was put there by its owner, and only where a room is new is it shell
	 */
	public static void build(ServerLevel level, List<Pocket.Site> cluster, List<Pocket.Site> before) {
		if (cluster.isEmpty()) return;
		int reach = Pocket.OUTER_RADIUS + 1;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

		// A geode further off than this cannot reach any block in this one's box, so it cannot
		// change what belongs there, and a big cluster is not asked about every block of every geode.
		double neighbourly = Pocket.OUTER_RADIUS + reach * Math.sqrt(3) + 1;

		for (Pocket.Site site : cluster) {
			BlockPos centre = site.centre();
			List<Pocket.Site> near = new java.util.ArrayList<>();
			for (Pocket.Site other : cluster) {
				if (other.distance(centre) <= neighbourly) near.add(other);
			}
			RandomSource random = RandomSource.create(centre.asLong() * 31L + 17L);
			for (int x = -reach; x <= reach; x++) {
				for (int y = -reach; y <= reach; y++) {
					for (int z = -reach; z <= reach; z++) {
						at.set(centre.getX() + x, centre.getY() + y, centre.getZ() + z);
						BlockState want = wanted(near, at, random);
						if (want == null) continue;
						BlockState have = level.getBlockState(at);
						if (want.isAir()) {
							// Hollow: only stone the cutter laid gives way to it.
							if (laid(have) && before.stream().noneMatch(old -> old.insideHollow(at))) level.setBlock(at, want, Block.UPDATE_CLIENTS);
							continue;
						}
						// Set into a hole in a floor, it is its owner's, as Pocket.isShell has it.
						if (!have.isAir() && !laid(have) && before.stream().anyMatch(old -> old.insideAmethyst(at))) continue;
						level.setBlock(at, want, Block.UPDATE_CLIENTS);
					}
				}
			}
		}
		for (Pocket.Site site : cluster) hangDoor(level, site);
	}

	/**
	 * What belongs at this block, for the cluster as a whole: air for a hollow, amethyst for a
	 * floor, a layer of shell by how deep it sits in the nearest skin, or null for open air
	 * outside every skin, which is left as it is.
	 */
	private static BlockState wanted(List<Pocket.Site> cluster, BlockPos pos, RandomSource random) {
		boolean inside = false;
		double nearest = Double.MAX_VALUE;
		for (Pocket.Site site : cluster) {
			double distance = site.distance(pos);
			nearest = Math.min(nearest, distance);
			if (site.insideHollow(pos)) return Blocks.AIR.defaultBlockState();
			if (site.insideAmethyst(pos)) inside = true;
		}
		if (inside) return Blocks.AMETHYST_BLOCK.defaultBlockState();
		if (nearest > Pocket.OUTER_RADIUS) return null;
		if (nearest >= Pocket.OUTER_RADIUS - 1) return Blocks.SMOOTH_BASALT.defaultBlockState();
		if (nearest >= Pocket.OUTER_RADIUS - 2) return Blocks.CALCITE.defaultBlockState();
		return random.nextInt(BUDDING_IN) == 0
			? Blocks.BUDDING_AMETHYST.defaultBlockState()
			: Blocks.AMETHYST_BLOCK.defaultBlockState();
	}

	/**
	 * The way out, which is the same door and is never removable, set into a frame cut for it.
	 *
	 * <p>The sphere is not trusted to make a doorway on its own: where the door stands the wall
	 * curves away, so the blocks either side, above and behind the door are laid as amethyst
	 * whatever the shell arithmetic made of them, and the sill under it too. Then the door goes
	 * in, and it is a door in a wall. The door is in whichever wall faces away from the cluster.
	 */
	private static void hangDoor(ServerLevel level, Pocket.Site site) {
		BlockPos bottom = site.door();
		Direction out = site.doorSide();
		BlockState frame = Blocks.AMETHYST_BLOCK.defaultBlockState();

		for (BlockPos half : new BlockPos[] {bottom, bottom.above()}) {
			level.setBlock(half.relative(out.getClockWise()), frame, Block.UPDATE_CLIENTS);
			level.setBlock(half.relative(out.getCounterClockWise()), frame, Block.UPDATE_CLIENTS);
			level.setBlock(half.relative(out), frame, Block.UPDATE_CLIENTS);
		}
		level.setBlock(bottom.above(2), frame, Block.UPDATE_CLIENTS);
		level.setBlock(bottom.below(), frame, Block.UPDATE_CLIENTS);

		// An earlier build stood the door a block further into the room. A geode cut then still
		// has it there, right in front of where the door goes now, so it is taken down first: a
		// door in the doorway of a door is no way out.
		BlockPos in = bottom.relative(out.getOpposite());
		for (BlockPos old : new BlockPos[] {in, in.above()}) {
			if (level.getBlockState(old).getBlock() instanceof AmethystDoorBlock) {
				level.setBlock(old, Blocks.AIR.defaultBlockState(), TAKEN_DOWN);
			}
		}

		BlockState lower = Main.AMETHYST_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, out)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
			.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);

		level.setBlock(bottom, lower, Block.UPDATE_ALL);
		level.setBlock(bottom.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER),
			Block.UPDATE_ALL);
	}

	/**
	 * Take down what is left of a geode that has been cut again nearby: stone the cutter laid,
	 * and the old door, wherever no geode of the cluster wants shell now. Left standing, the old
	 * sphere's far side hangs on in the empty with a door in it that leads nowhere.
	 */
	public static void clearStale(ServerLevel level, Pocket.Site was, List<Pocket.Site> cluster) {
		int reach = Pocket.OUTER_RADIUS + 1;
		BlockPos centre = was.centre();
		for (BlockPos at : BlockPos.betweenClosed(centre.offset(-reach, -reach, -reach), centre.offset(reach, reach, reach))) {
			if (cluster.stream().anyMatch(site -> site.insideShell(at))) continue;
			BlockState have = level.getBlockState(at);
			if (laid(have) || have.getBlock() instanceof AmethystDoorBlock) {
				level.setBlock(at, Blocks.AIR.defaultBlockState(), TAKEN_DOWN);
			}
		}
	}

	private static final int BARREL = 27;
	/** Without a word to the other half of a door, which would fall as an item on hearing of it. */
	private static final int TAKEN_DOWN = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private record Carried(BlockPos offset, BlockState state, CompoundTag kept) {}

	/** What stood in a hollow, taken up and not yet set down. */
	public static final class Load {
		private final BlockPos from;
		private final List<Carried> pieces = new java.util.ArrayList<>();

		private Load(BlockPos from) {
			this.from = from;
		}
	}

	/**
	 * Take up everything in a hollow, block for block, chests and their contents with it, to be
	 * {@link #setDown} in another. The old hollow is left bare.
	 *
	 * <p>In two halves so the new room can be cut in between. The two can overlap, and a room set
	 * down first would have its own amethyst cleared as the shell it stands in the place of.
	 *
	 * <p>Read whole, then cleared, with no shape updates anywhere in it. Done a block at a time it
	 * took double chests apart: clearing one half told the other its partner had gone, vanilla made
	 * it a single on the spot, and a single is what then got carried.
	 */
	public static Load takeUp(ServerLevel level, BlockPos from) {
		int r = Pocket.INNER_RADIUS;
		int floorAbove = -Pocket.FLOOR_DROP + 1;
		Load load = new Load(from);

		for (int x = -r; x <= r; x++) {
			for (int y = floorAbove; y <= r; y++) {
				for (int z = -r; z <= r; z++) {
					if (Math.sqrt(x * x + y * y + z * z) >= r - 0.5) continue;
					BlockPos src = from.offset(x, y, z);
					BlockState state = level.getBlockState(src);
					if (state.isAir()) continue;
					BlockEntity entity = level.getBlockEntity(src);
					load.pieces.add(new Carried(new BlockPos(x, y, z), state,
						entity == null ? null : entity.saveWithFullMetadata(level.registryAccess())));
				}
			}
		}
		for (Carried piece : load.pieces) {
			BlockPos src = from.offset(piece.offset());
			level.removeBlockEntity(src);
			level.setBlock(src, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		return load;
	}

	/**
	 * Set down in a hollow already cut what was taken up from another, and bring whatever was living
	 * or hanging there. A block that would land on a neighbour's building or on somebody standing
	 * there is packed into barrels in the room instead, with whatever was in it.
	 *
	 * @return how many barrels that took
	 */
	public static int setDown(ServerLevel level, Load load, Pocket.Site room) {
		BlockPos to = room.centre();
		List<ItemStack> homeless = new java.util.ArrayList<>();
		for (Carried piece : load.pieces) {
			BlockPos dst = to.offset(piece.offset());
			BlockEntity moved = piece.kept() == null ? null
				: BlockEntity.loadStatic(dst, piece.state(), piece.kept(), level.registryAccess());
			if (inTheWay(level, dst, piece.state())) {
				homeless.addAll(packed(level, dst, piece.state(), moved));
				continue;
			}
			level.setBlock(dst, piece.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			if (moved != null) level.setBlockEntity(moved);
		}

		AABB hollow = new AABB(load.from).inflate(Pocket.INNER_RADIUS);
		BlockPos shift = to.subtract(load.from);
		for (Entity entity : level.getEntities((Entity) null, hollow, e -> !(e instanceof Player))) {
			entity.teleportTo(level, entity.getX() + shift.getX(), entity.getY() + shift.getY(),
				entity.getZ() + shift.getZ(), Set.of(), entity.getYRot(), entity.getXRot(), false);
		}
		return pack(level, homeless, room);
	}

	/**
	 * Whether a carried block would land on something: where the hollow it is carried into
	 * overlaps a neighbour's room, that room's own building, or somebody standing in it.
	 */
	private static boolean inTheWay(ServerLevel level, BlockPos dst, BlockState carried) {
		if (!level.getBlockState(dst).isAir()) return true;
		return !carried.getCollisionShape(level, dst).isEmpty()
			&& !level.getEntitiesOfClass(Player.class, new AABB(dst)).isEmpty();
	}

	/** A carried block that had nowhere to land, as items: the block itself, whole, and what was in it. */
	private static List<ItemStack> packed(ServerLevel level, BlockPos dst, BlockState state, BlockEntity kept) {
		ItemStack gentle = new ItemStack(Items.NETHERITE_PICKAXE);
		gentle.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
		List<ItemStack> items = new java.util.ArrayList<>(Block.getDrops(state, level, dst, kept, null, gentle));
		// A shulker box carries its contents inside its own item; anything else spills them.
		if (kept instanceof Container container && !(kept instanceof ShulkerBoxBlockEntity)) {
			for (int slot = 0; slot < container.getContainerSize(); slot++) items.add(container.removeItemNoUpdate(slot));
		}
		items.removeIf(ItemStack::isEmpty);
		return items;
	}

	/** Stand as many barrels about the room as these items need. Only what no barrel finds a place for falls to the floor. */
	private static int pack(ServerLevel level, List<ItemStack> items, Pocket.Site room) {
		int barrels = 0;
		java.util.ArrayDeque<ItemStack> left = new java.util.ArrayDeque<>(items);
		while (!left.isEmpty()) {
			SimpleContainer load = new SimpleContainer(BARREL);
			while (!left.isEmpty() && load.canAddItem(left.peek())) {
				ItemStack over = load.addItem(left.poll());
				if (!over.isEmpty()) left.push(over);
			}
			BlockPos at = placeFor(level, room);
			if (at == null) {
				Containers.dropContents(level, room.arrival(), load);
				continue;
			}
			level.setBlock(at, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Block.UPDATE_CLIENTS);
			if (level.getBlockEntity(at) instanceof BarrelBlockEntity barrel) {
				// Named first: taking on components takes on their contents too, which here are none.
				barrel.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder()
					.set(DataComponents.CUSTOM_NAME, Component.literal("From where the geodes met")).build());
				for (int slot = 0; slot < BARREL; slot++) barrel.setItem(slot, load.getItem(slot));
			}
			barrels++;
		}
		return barrels;
	}

	/** Open air in this room with something to stand on, lowest and then nearest the middle first, clear of the way in. */
	private static BlockPos placeFor(ServerLevel level, Pocket.Site room) {
		int r = Pocket.INNER_RADIUS;
		BlockPos centre = room.centre(), best = null;
		double least = Double.MAX_VALUE;
		for (BlockPos at : BlockPos.betweenClosed(centre.offset(-r, -r, -r), centre.offset(r, r, r))) {
			if (!room.insideHollow(at) || at.closerThan(room.door(), 3) || at.closerThan(room.arrival(), 2)) continue;
			double far = (at.getY() - centre.getY() + r) * 1000.0 + at.distSqr(centre);
			if (far >= least || !level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()) continue;
			if (!level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) continue;
			if (!level.getEntitiesOfClass(Player.class, new AABB(at)).isEmpty()) continue;
			best = at.immutable();
			least = far;
		}
		return best;
	}

	/**
	 * Put double chests back together in a hollow.
	 *
	 * <p>A chest that says it is a left or right half, with a chest of its own facing standing
	 * where its partner should be but calling itself single, is a pair that came apart; the
	 * partner is told which half it is. Two singles side by side are left alone - a player can
	 * mean that.
	 */
	public static int mendChests(ServerLevel level, BlockPos centre) {
		int r = Pocket.INNER_RADIUS;
		int mended = 0;
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-r, -r, -r), centre.offset(r, r, r))) {
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock)) continue;
			net.minecraft.world.level.block.state.properties.ChestType type = state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE);
			if (type == net.minecraft.world.level.block.state.properties.ChestType.SINGLE) continue;
			Direction toward = net.minecraft.world.level.block.ChestBlock.getConnectedDirection(state);
			BlockPos partnerPos = pos.relative(toward);
			BlockState partner = level.getBlockState(partnerPos);
			if (!partner.is(state.getBlock())) continue;
			if (partner.getValue(net.minecraft.world.level.block.ChestBlock.FACING) != state.getValue(net.minecraft.world.level.block.ChestBlock.FACING)) continue;
			if (partner.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) continue;
			level.setBlock(partnerPos.immutable(), partner.setValue(net.minecraft.world.level.block.ChestBlock.TYPE, type.getOpposite()),
				Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			mended++;
		}
		return mended;
	}
}
