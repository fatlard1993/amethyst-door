package justfatlard.amethyst_door.gametest;

import justfatlard.amethyst_door.AmethystDoorBlock;
import justfatlard.amethyst_door.Main;
import justfatlard.amethyst_door.PocketVault;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Into the geode from a real ship flying over the End's void, and back aboard her: standing on her
 * deck, sitting on her cushion, with somebody still aboard to keep her loaded and with nobody, after she
 * has sailed on and turned, moored when they went in and sailed off after, and with her gone for good.
 * SophiaDragon fell out of the world this way on 28 December.
 *
 * <p>Big Boats is loaded beside it with -Ptest.addMods, and reached by name, so that building this
 * mod does not need it. Without it there is no ship, and this says so and leaves.
 */
public final class BackAboardShip implements FabricClientGameTest {
	private static final int X = Trip.VOID.getX(), DECK = Trip.VOID.getY(), Z = Trip.VOID.getZ();
	private static final int TOP = DECK + 1;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!FabricLoader.getInstance().isModLoaded("big-boats-justfatlard")) {
			System.out.println("[amethyst-door test] SKIPPED BackAboardShip: Big Boats is not loaded");
			return;
		}
		Smoke.run(context, Main.MOD_ID, session -> {
			session.onServer(server -> session.player().setGameMode(GameType.SPECTATOR));
			session.onServer(server -> {
				Trip.put(session.player(), server.getLevel(Level.END), new Vec3(X, TOP + 4, Z));
				PocketVault.get(server).plotFor(session.player().getUUID());
			});
			context.waitTicks(40);
			end(session, "fill %d %d %d %d %d %d minecraft:oak_planks".formatted(X - 3, DECK, Z - 4, X + 3, DECK, Z + 4));
			end(session, "setblock %d %d %d minecraft:spruce_log".formatted(X, TOP, Z - 4));
			end(session, "setblock %d %d %d big-boats-justfatlard:helm".formatted(X, TOP + 1, Z - 4));
			end(session, "summon big-boats-justfatlard:christening_bottle %d %d %d {Motion:[0.0,-0.4,0.0]}".formatted(X + 1, TOP + 6, Z - 1));
			context.waitTicks(60);
			session.onServer(server -> session.player().setGameMode(GameType.SURVIVAL));
			session.onServer(server -> {
				Entity ship = ship(server);
				Trip.check(ship != null, "no ship: the scene never christened");
				Trip.check((boolean) call(ship, "tryMount", net.minecraft.world.entity.player.Player.class, session.player()), "the ship took no pilot");
				castOff(server);
				session.player().stopRiding();
				Cushion seat = new Cushion(EntityTypes.CUSHION, server.getLevel(Level.END));
				seat.setPos(X + 2.5, TOP, Z + 2.5);
				server.getLevel(Level.END).addFreshEntity(seat);
				Trip.put(session.player(), server.getLevel(Level.END), new Vec3(X + 0.5, TOP, Z + 1.5));
			});
			context.waitTicks(100);
			session.onServer(server -> {
				Trip.check(server.getLevel(Level.END).getBlockState(Trip.VOID).isAir(), "she is still blocks: she never set sail");
				Trip.check(session.player().getY() > TOP - 0.6, "nobody can stand on her to begin with: at " + session.player().position());
			});

			List<String> wrong = new ArrayList<>();
			for (boolean seated : new boolean[] {false, true}) for (boolean away : new boolean[] {false, true}) {
				String which = (seated ? "seated" : "standing") + (away ? ", nobody left aboard" : ", somebody still aboard");
				session.onServer(server -> castOff(server));
				context.waitTicks(20);
				session.onServer(server -> {
					ServerLevel end = server.getLevel(Level.END);
					ServerPlayer player = session.player();
					Trip.put(player, end, new Vec3(X + 0.5, TOP, Z + 1.5));
					if (seated) {
						var seats = end.getEntitiesOfClass(Cushion.class, new AABB(Trip.VOID).inflate(12));
						Trip.check(!seats.isEmpty(), "the seat aboard is gone");
						Trip.check(player.startRiding(seats.get(0), true, false), "the seat was not taken");
					}
				});
				context.waitTicks(40);
				double[] left = new double[1];
				session.onServer(server -> {
					left[0] = session.player().getY();
					keepLoaded(server, !away);
					Trip.check(AmethystDoorBlock.visit(session.player()), which + ": the trip in was refused");
				});
				boolean gone = false;
				for (int t = 0; t < (away ? 1200 : 5) && !gone; t++) {
					context.waitTicks(1);
					boolean[] now = new boolean[1];
					session.onServer(server -> now[0] = ship(server) == null);
					gone = now[0];
				}
				Trip.check(gone == away, which + ": the ship was " + (gone ? "" : "not ") + "put away");
				session.onServer(server -> Trip.leave(session.player()));
				double[] low = {Double.MAX_VALUE};
				boolean[] still = {false};
				int held = 0;
				// Past the longest anybody is held for her, and the wait for their own game to have her.
				for (int t = 0; t < 300 && low[0] > TOP - 3; t++) {
					context.waitTicks(1);
					session.onServer(server -> {
						low[0] = Math.min(low[0], session.player().getY());
						still[0] = session.player().isNoGravity();
						// Caught before the void, so the next way is tried as well.
						if (low[0] <= TOP - 3) Trip.put(session.player(), server.overworld(), Vec3.atBottomCenterOf(server.overworld().getRespawnData().pos()));
					});
					if (still[0]) held = t + 1;
				}
				boolean[] aboard = {false};
				session.onServer(server -> aboard[0] = session.player().level().dimension().equals(Level.END) && session.player().getY() > TOP - 0.1);
				boolean ok = low[0] > TOP - 1 && aboard[0] && !still[0];
				System.out.println("[amethyst-door test] " + which + ": went in at " + left[0] + ", lowest after " + low[0] + " with her deck at " + TOP + ", held for " + held + " ticks" + (ok ? ", aboard" : ", NOT ABOARD"));
				if (ok && held > 100) wrong.add(which + " was left floating for " + held + " ticks");
				if (!ok) wrong.add(which + (low[0] <= TOP - 3 ? " fell off her into the void" : still[0] ? " is held still" : " is not back on her deck"));
			}
			// Somebody lost here is no longer aboard for what follows.
			Trip.check(wrong.isEmpty(), "coming back to a ship over the void: " + String.join("; ", wrong));
			for (boolean away : new boolean[] {false, true}) {
				String which = "she sailed on and turned" + (away ? ", and was put away" : "");
				session.onServer(server -> castOff(server));
				context.waitTicks(20);
				session.onServer(server -> Trip.put(session.player(), server.getLevel(Level.END), spotOn(ship(server))));
				context.waitTicks(40);
				Vec3[] on = new Vec3[1];
				session.onServer(server -> {
					Entity ship = ship(server);
					on[0] = session.player().position().subtract(ship.position()).yRot((float) Math.toRadians(ship.getYRot()));
					Trip.check(AmethystDoorBlock.visit(session.player()), which + ": the trip in was refused");
					// Out of sight of where she was, for the one that is put away: found by where she was last seen, and not by looking about there.
					keepLoaded(server, true);
					sail(ship, away ? 300 : 40, 90);
				});
				context.waitTicks(10);
				session.onServer(server -> keepLoaded(server, !away));
				boolean gone = false;
				for (int t = 0; t < (away ? 1200 : 10) && !gone; t++) {
					context.waitTicks(1);
					boolean[] now = new boolean[1];
					session.onServer(server -> now[0] = ship(server) == null);
					gone = now[0];
				}
				Trip.check(gone == away, which + ": the ship was " + (gone ? "" : "not ") + "put away");
				session.onServer(server -> Trip.leave(session.player()));
				context.waitTicks(300);
				session.onServer(server -> {
					ServerPlayer player = session.player();
					Entity ship = ship(server);
					Vec3 want = ship == null ? null : ship.position().add(on[0].yRot((float) -Math.toRadians(ship.getYRot())));
					boolean ok = want != null && player.level() == ship.level() && player.position().distanceTo(want) < 1 && !player.isNoGravity();
					System.out.println("[amethyst-door test] " + which + ": back at " + player.position() + ", the same spot aboard is " + want + (ok ? ", aboard" : ", NOT ABOARD"));
					if (!ok) wrong.add(which + ": not back on the same spot aboard");
				});
			}
			// In port when they went in: her deck is only blocks then, and somebody else sails her off.
			for (boolean moored : new boolean[] {false, true}) {
				String which = "she was moored, and sailed on" + (moored ? " to another mooring" : "");
				session.onServer(server -> castOff(server));
				context.waitTicks(20);
				Vec3[] on = new Vec3[1];
				session.onServer(server -> {
					keepLoaded(server, true);
					Entity ship = ship(server);
					on[0] = spotOn(ship).subtract(ship.position()).yRot((float) Math.toRadians(ship.getYRot()));
					moor(ship);
					Trip.put(session.player(), server.getLevel(Level.END), aboard(ship, on[0]));
				});
				context.waitTicks(40);
				Vec3[] left = new Vec3[1];
				session.onServer(server -> {
					left[0] = session.player().position();
					Trip.check((boolean) call(ship(server), "isDocked", null, null), which + ": she is not in port: the test cannot tell");
					Trip.check(left[0].distanceTo(aboard(ship(server), on[0])) < 1, which + ": they are not standing on her to begin with");
					Trip.check(AmethystDoorBlock.visit(session.player()), which + ": the trip in was refused");
				});
				context.waitTicks(20);
				session.onServer(server -> {
					castOff(server);
					sail(ship(server), 24, 90);
				});
				context.waitTicks(20);
				if (moored) session.onServer(server -> moor(ship(server)));
				context.waitTicks(20);
				session.onServer(server -> Trip.leave(session.player()));
				context.waitTicks(300);
				session.onServer(server -> {
					ServerPlayer player = session.player();
					Vec3 want = aboard(ship(server), on[0]);
					Trip.check(want.distanceTo(left[0]) > 8, which + ": she hardly moved: the test cannot tell");
					boolean ok = player.level() == ship(server).level() && player.position().distanceTo(want) < 1.5 && !player.isNoGravity();
					System.out.println("[amethyst-door test] " + which + ": went in at " + left[0] + ", back at " + player.position() + ", the same spot aboard is " + want + (ok ? ", aboard" : ", NOT ABOARD"));
					if (!ok) wrong.add(which + ": not back on the same spot aboard");
				});
			}
			// Broken up while they are inside: nothing to wait for, and never the void.
			session.onServer(server -> castOff(server));
			context.waitTicks(20);
			session.onServer(server -> Trip.put(session.player(), server.getLevel(Level.END), spotOn(ship(server))));
			context.waitTicks(40);
			session.onServer(server -> {
				Trip.check(AmethystDoorBlock.visit(session.player()), "the last trip in was refused");
				Entity ship = ship(server);
				Trip.check(ship != null, "she was put away before she could be broken up");
				BlockPos at = ship.blockPosition();
				// Removed, she sets her blocks down where she is: those go as well.
				ship.discard();
				for (BlockPos block : BlockPos.betweenClosed(at.offset(-14, -8, -14), at.offset(14, 8, 14))) {
					server.getLevel(Level.END).setBlock(block, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
				}
				Trip.leave(session.player());
			});
			context.waitTicks(240);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				if (!player.isAlive() || player.level() != server.overworld() || player.isNoGravity()) wrong.add("with the ship gone for good they are at " + player.position() + " in " + player.level().dimension());
			});
			Trip.check(wrong.isEmpty(), "coming back to a ship over the void: " + String.join("; ", wrong));
			System.out.println("[amethyst-door test] PASSED BackAboardShip");
		});
	}

	/** The End kept loaded all the way she sails here, as somebody else aboard keeps it: she is put away the moment nobody is there. */
	private static void keepLoaded(MinecraftServer server, boolean kept) {
		for (int x = (X - 64) >> 4; x <= (X + 480) >> 4; x++) for (int z = (Z - 64) >> 4; z <= (Z + 64) >> 4; z++) server.getLevel(Level.END).setChunkForced(x, z, kept);
	}

	/** Under sail with a cow at the helm: read back from disk she docks herself, and a docked ship's deck is only blocks. */
	private static void castOff(MinecraftServer server) {
		Entity ship = ship(server);
		Trip.check(ship != null, "no ship to cast off");
		if ((boolean) call(ship, "isDocked", null, null)) call(ship, "undock", null, null);
		if (ship.getPassengers().stream().noneMatch(rider -> !(rider instanceof ServerPlayer))) {
			ServerLevel end = server.getLevel(Level.END);
			var cow = EntityTypes.COW.create(end, EntitySpawnReason.COMMAND);
			cow.snapTo(ship.getX(), ship.getY(), ship.getZ(), 0, 0);
			cow.setPersistenceRequired();
			end.addFreshEntity(cow);
			Trip.check(cow.startRiding(ship, true, false), "no second rider to keep her flying");
		}
		Trip.check(!(boolean) call(ship, "isDocked", null, null), "she would not cast off");
	}

	/** Nobody at her helm: she docks. */
	private static void moor(Entity ship) {
		for (Entity rider : List.copyOf(ship.getPassengers())) {
			rider.stopRiding();
			if (!(rider instanceof ServerPlayer)) rider.discard();
		}
		Trip.check((boolean) call(ship, "isDocked", null, null), "she would not dock");
	}

	private static Vec3 aboard(Entity ship, Vec3 spot) {
		return ship.position().add(spot.yRot((float) -Math.toRadians(ship.getYRot())));
	}

	/** On her deck, away from her mast and seats. */
	private static Vec3 spotOn(Entity ship) {
		Vec3 along = new Vec3(ship.getX(), ship.getY(), ship.getZ());
		for (double out = 2; out < 7; out += 0.5) for (int turn = 0; turn < 8; turn++) {
			Vec3 at = along.add(new Vec3(0, 0, out).yRot((float) (turn * Math.PI / 4)));
			AABB feet = new AABB(at.x - 0.3, TOP - 0.2, at.z - 0.3, at.x + 0.3, TOP - 0.05, at.z + 0.3);
			AABB body = new AABB(at.x - 0.3, TOP + 0.05, at.z - 0.3, at.x + 0.3, TOP + 1.8, at.z + 0.3);
			var decks = justfatlard.pandorical.structure.StructureRegistry.INSTANCE;
			if (!decks.collisions(ship.level(), null, feet).isEmpty() && decks.collisions(ship.level(), null, body).isEmpty()) return new Vec3(at.x, TOP, at.z);
		}
		throw new AssertionError("no deck about the ship to stand on");
	}

	/** Sets her somewhere else on another heading, as if somebody had flown her there. */
	private static void sail(Entity ship, double by, float turn) {
		try {
			Class<?> her = ship.getClass();
			var helmX = her.getDeclaredField("helmX");
			var yaw = her.getDeclaredField("yawRadians");
			helmX.setAccessible(true);
			yaw.setAccessible(true);
			helmX.setDouble(ship, helmX.getDouble(ship) + by);
			yaw.setFloat(ship, (float) Math.toRadians(ship.getYRot() + turn));
			ship.setYRot(ship.getYRot() + turn);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("could not sail the ship on", e);
		}
	}

	private static void end(Smoke.Session session, String command) {
		session.onServer(server -> server.getCommands().performPrefixedCommand(
			server.createCommandSourceStack().withLevel(server.getLevel(Level.END)), command));
	}

	private static Entity ship(MinecraftServer server) {
		for (Entity entity : server.getLevel(Level.END).getAllEntities()) {
			if (BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("big-boats-justfatlard")
				&& entity.getClass().getSimpleName().equals("MultiBlockShipEntity")) return entity;
		}
		return null;
	}

	private static Object call(Entity ship, String name, Class<?> takes, Object with) {
		try {
			for (var method : ship.getClass().getMethods()) {
				if (method.getName().equals(name) && method.getParameterCount() == (takes == null ? 0 : 1)) return takes == null ? method.invoke(ship) : method.invoke(ship, with);
			}
			throw new AssertionError("no " + name + " on a ship");
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("could not " + name + " the ship", e);
		}
	}
}
