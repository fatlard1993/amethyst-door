package justfatlard.amethyst_door.gametest;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.api.RealmApi;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stand-ins at init: a world another mod holds the player's things in (an arena, the classroom),
 * and a gate holding players short of play (a password pen), for the tests to switch on.
 */
public final class TestRealms implements ModInitializer {
	public static final ResourceKey<Level> HELD = ResourceKey.create(Registries.DIMENSION,
		Identifier.fromNamespaceAndPath("amethyst-door-gametest", "held_standin"));
	public static final Set<UUID> PENNED = ConcurrentHashMap.newKeySet();

	@Override
	public void onInitialize() {
		PandoricalApi.realms().register(RealmApi.Realm.covering(Identifier.fromNamespaceAndPath("amethyst-door-gametest", "held"),
			Component.literal("the held stand-in"), Set.of(HELD), RealmApi.Trait.HOLDS_PACK));
		PandoricalApi.heldWhile(player -> PENNED.contains(player.getUUID()));
	}
}
