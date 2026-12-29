package justfatlard.amethyst_door;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import justfatlard.pandorical.api.LandingApi;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.structure.StructureRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where the way out sets somebody down. The spot they left from, where it still holds them; else
 * the nearest ground to it. A ship may be moored when they go in and gone when they come out, and
 * the deck of a ship under sail is no block of the world's: the ship is
 * read from disk some while after her deck is stood on, and until then there is only the fall. She
 * may have sailed on besides. So a spot on her is kept as a spot on her, and followed for as long as
 * she is loaded; whoever comes back to it is held there, without weight, until she is under them;
 * and where she never comes, set down on the ground or water below, or at spawn over the void.
 */
final class WayBack {
	private WayBack() {}

	/** How long somebody is held for a ship that may have sailed, once what stands about there has been read from disk. */
	private static final int WAIT = 200;
	/** How long they are held for that to be read at all. */
	private static final int NEVER_READ = 1200;
	/** How far from where a ship is counted her deck may reach. */
	private static final double LONGEST_SHIP = 96;
	/** How often somebody held is brought along with a ship that is moving. */
	private static final int KEEP_UP = 5;
	/** How long the server has had her before a player's own game is trusted to have her too. */
	private static final int SETTLED = 40;
	/** How long after they are let go a fall through her is still caught. */
	private static final int WATCHED = 100;
	/** On somebody held, so one who quits meanwhile is held again when they are back and never left weightless. */
	private static final String HELD_TAG = "amethyst-door.held";

	private static final class Held {
		Vec3 at;
		final PocketVault.@Nullable Aboard aboard;
		int held, waited, there, since = -1;

		Held(Vec3 at, PocketVault.@Nullable Aboard aboard) {
			this.at = at;
			this.aboard = aboard;
		}
	}

	private static final Map<UUID, Held> HELD = new HashMap<>();

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WayBack::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> HELD.clear());
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ServerPlayer player && player.entityTags().contains(HELD_TAG) && !HELD.containsKey(player.getUUID())) {
				PocketVault.Doorstep step = PocketVault.get(level.getServer()).doorstepOf(player.getUUID());
				HELD.put(player.getUUID(), new Held(player.position(), step == null ? null : step.aboard().orElse(null)));
			}
		});
		// The last anybody sees of a ship, which is where she will be found again.
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof LivingEntity) return;
			Entity.RemovalReason why = entity.getRemovalReason();
			follow(level.getServer(), entity, level, why == null || why.shouldSave());
		});
	}

	/** Moves every doorstep on this ship to where she has it now, or, where she is no more, leaves it as a spot like any other. */
	private static void follow(MinecraftServer server, Entity ship, ServerLevel level, boolean there) {
		PocketVault vault = PocketVault.get(server);
		vault.aboard().forEach((player, step) -> {
			PocketVault.Aboard aboard = step.aboard().orElseThrow();
			if (!aboard.ship().equals(ship.getUUID())) return;
			Vec3 at = on(ship, aboard);
			float yaw = there ? ship.getYRot() + aboard.yaw() : step.yaw();
			vault.rememberDoorstep(player, new PocketVault.Doorstep(level.dimension(), at.x, at.y, at.z, yaw, step.pitch(),
				there ? step.aboard() : java.util.Optional.empty()));
		});
	}

	/** Where this spot on her is in the world, as she stands now. */
	private static Vec3 on(Entity ship, PocketVault.Aboard aboard) {
		return ship.position().add(aboard.spot().yRot((float) -Math.toRadians(ship.getYRot())));
	}

	private static @Nullable Entity find(MinecraftServer server, UUID ship) {
		for (ServerLevel level : server.getAllLevels()) {
			Entity found = level.getEntity(ship);
			if (found != null && !found.isRemoved()) return found;
		}
		return null;
	}

	/** Where this player is standing, to be led back to. */
	static PocketVault.Doorstep doorstep(ServerPlayer player, ServerLevel level) {
		Vec3 at = standing(player);
		Entity ship = shipUnder(level, at);
		return new PocketVault.Doorstep(level.dimension(), at.x, at.y, at.z, player.getYRot(), player.getXRot(),
			java.util.Optional.ofNullable(ship).map(her -> new PocketVault.Aboard(her.getUUID(),
				at.subtract(her.position()).yRot((float) Math.toRadians(her.getYRot())), player.getYRot() - her.getYRot())));
	}

	/** The ship whose deck is under this spot, moored or under sail: at sea, the one that, left out of the asking, leaves no deck there. */
	private static @Nullable Entity shipUnder(ServerLevel level, Vec3 at) {
		if (!deckUnder(level, at)) return MooredShips.under(level, at, LONGEST_SHIP);
		for (Entity entity : level.getEntities((Entity) null, new AABB(at, at).inflate(LONGEST_SHIP), e -> !(e instanceof LivingEntity) && e.getVehicle() == null)) {
			if (StructureRegistry.INSTANCE.collisions(level, entity, under(at)).isEmpty()) return entity;
		}
		return null;
	}

	/** The spot to write down for somebody going in. One who is seated is written down on what their seat stands on. */
	static Vec3 standing(ServerPlayer player) {
		return player.getVehicle() == null ? player.position()
			: new Vec3(player.getX(), Math.max(player.getY(), player.getVehicle().getY()), player.getZ());
	}

	/** Whether a ship's deck, or any structure that can be walked on, is just under this spot. */
	static boolean deckUnder(ServerLevel level, Vec3 at) {
		return !StructureRegistry.INSTANCE.collisions(level, null, under(at)).isEmpty();
	}

	/** A ship put away while sailing docks as she goes, so she may come back from disk as blocks. Somebody without weight is never on the ground. */
	private static boolean blocksUnder(ServerLevel level, ServerPlayer player) {
		return level.getBlockCollisions(player, under(player.position())).iterator().hasNext();
	}

	private static AABB under(Vec3 at) {
		return new AABB(at.x - 0.3, at.y - 1.5, at.z - 0.3, at.x + 0.3, at.y + 0.1, at.z + 0.3);
	}

	/** Sets the player down for this doorstep, which is written down in {@code home}. */
	static void lead(ServerPlayer player, ServerLevel home, PocketVault.Doorstep doorstep) {
		PocketVault.Aboard aboard = doorstep.aboard().orElse(null);
		Entity ship = aboard == null ? null : find(home.getServer(), aboard.ship());
		if (ship != null) {
			// She is about: to where she is now, whichever way she has turned and whatever world she is in.
			follow(home.getServer(), ship, (ServerLevel) ship.level(), true);
			doorstep = PocketVault.get(home.getServer()).doorstepOf(player.getUUID());
			home = (ServerLevel) ship.level();
		}
		Vec3 spot = new Vec3(doorstep.x(), doorstep.y(), doorstep.z());
		LandingApi.Spot by = PandoricalApi.landing().near(player, home, spot.x, spot.y, spot.z);
		if (player.getAbilities().mayfly || home.getFluidState(BlockPos.containing(spot)).is(FluidTags.WATER)
				|| by.found() && (aboard == null || by.at().equals(spot))) {
			go(player, home, by.found() ? by.at() : spot, doorstep.yaw(), doorstep.pitch());
			return;
		}
		go(player, home, spot, doorstep.yaw(), doorstep.pitch());
		if (player.level() == home) hold(player, new Held(spot, aboard));
	}

	private static void hold(ServerPlayer player, Held held) {
		HELD.put(player.getUUID(), held);
		player.addTag(HELD_TAG);
		player.setNoGravity(true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
	}

	private static void letGo(ServerPlayer player) {
		player.removeTag(HELD_TAG);
		player.setNoGravity(false);
		player.resetFallDistance();
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Held>> all = HELD.entrySet().iterator(); all.hasNext();) {
			Map.Entry<UUID, Held> entry = all.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Held held = entry.getValue();
			// Quit: the tag has them held again when they are back.
			if (player == null) {
				all.remove();
				continue;
			}
			ServerLevel level = player.level();
			// Dead, sat down, or gone somewhere else entirely.
			if (!player.isAlive() || player.isPassenger() || player.position().distanceTo(held.at) > 64) {
				letGo(player);
				all.remove();
				continue;
			}
			if (held.since >= 0) {
				if (++held.since > WATCHED) {
					all.remove();
				} else if (player.getY() < held.at.y - 2 && !player.onGround() && !deckUnder(level, player.position())) {
					// Their own game did not have her deck yet after all.
					all.remove();
					Entity ship = held.aboard == null ? null : level.getEntity(held.aboard.ship());
					Held again = new Held(ship == null ? held.at : on(ship, held.aboard), held.aboard);
					go(player, level, again.at, player.getYRot(), player.getXRot());
					hold(player, again);
					return;
				}
				continue;
			}
			player.resetFallDistance();
			Entity ship = held.aboard == null ? null : level.getEntity(held.aboard.ship());
			if (ship != null) {
				held.at = on(ship, held.aboard);
				if (!deckUnder(level, player.position()) && held.held % KEEP_UP == 0 && player.position().distanceTo(held.at) > 0.5) {
					go(player, level, held.at, player.getYRot(), player.getXRot());
				}
			}
			held.held++;
			if (level.areEntitiesLoaded(ChunkPos.pack(BlockPos.containing(held.at)))) held.waited++;
			held.there = player.onGround() || deckUnder(level, player.position()) || blocksUnder(level, player) ? held.there + 1 : 0;
			if (held.there >= SETTLED) {
				letGo(player);
				held.since = 0;
			} else if ((held.waited >= WAIT || held.held >= NEVER_READ) && held.there == 0) {
				all.remove();
				letGo(player);
				ashore(player, level, held.at);
			}
		}
	}

	/** No ship came: the nearest ground, else the ground or water straight below, else spawn. */
	private static void ashore(ServerPlayer player, ServerLevel level, Vec3 spot) {
		Vec3 ground = below(player, level, spot);
		if (ground != null) {
			go(player, level, ground, player.getYRot(), player.getXRot());
			return;
		}
		toSpawn(player);
		player.sendSystemMessage(Component.translatableWithFallback("amethyst-door-justfatlard.door.ground_gone",
			"There is nothing left to stand on where you came in, so the door led to spawn."));
	}

	private static @Nullable Vec3 below(ServerPlayer player, ServerLevel level, Vec3 spot) {
		LandingApi.Spot by = PandoricalApi.landing().near(player, level, spot.x, spot.y, spot.z);
		if (by.found()) return by.at();
		BlockPos.MutableBlockPos at = BlockPos.containing(spot).mutable();
		for (; at.getY() >= level.getMinY(); at.move(0, -1, 0)) {
			if (level.getFluidState(at).is(FluidTags.WATER)) return new Vec3(spot.x, at.getY(), spot.z);
			BlockState state = level.getBlockState(at);
			if (!state.getFluidState().isEmpty()) return null;
			if (state.getCollisionShape(level, at).isEmpty()) continue;
			LandingApi.Spot under = PandoricalApi.landing().near(player, level, spot.x, at.getY() + 1, spot.z);
			return under.found() ? under.at() : null;
		}
		return null;
	}

	/** The one place that always exists, and better than being left in a sealed room. */
	static void toSpawn(ServerPlayer player) {
		ServerLevel level = player.level().getServer().overworld();
		go(player, level, Vec3.atBottomCenterOf(level.getRespawnData().pos()), 0, 0);
	}

	private static void go(ServerPlayer player, ServerLevel level, Vec3 at, float yaw, float pitch) {
		PandoricalApi.visits().throughDoor(() -> player.teleportTo(level, at.x, at.y, at.z, Set.<Relative>of(), yaw, pitch, true));
	}
}
