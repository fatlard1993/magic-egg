package justfatlard.magic_egg.gametest;

import justfatlard.pandorical.gametest.Curios;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.HashSet;
import java.util.Set;

/** A wandering trader's curio can be an egg holding one pleasant creature, which is what comes out of it. */
public final class TraderCurio implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Smoke.full()) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			String wrong = world.getServer().computeOnServer(s -> wrong(s.overworld(), world.getConnection().getServerPlayer().blockPosition()));
			if (!wrong.isEmpty()) throw new AssertionError(wrong);
		}
		System.out.println("[magic-egg test] PASSED TraderCurio");
	}

	private static String wrong(ServerLevel level, BlockPos at) {
		Set<EntityType<?>> hatched = new HashSet<>();
		Set<Parrot.Variant> parrots = new HashSet<>();
		for (MerchantOffer offer : Curios.offers(level, at, "magic-egg-justfatlard:curio", 150)) {
			ItemStack egg = offer.getResult();
			EntityType<?> type = TypedEntityData.getType(egg);
			if (type == null) return egg + " holds nothing";
			Entity creature = type.spawn(level, egg, null, at, EntitySpawnReason.SPAWN_ITEM_USE, true, false);
			if (creature == null) return "nothing came out of " + egg;
			if (creature instanceof Enemy) return "a monster came out of " + egg;
			CompoundTag held = egg.get(DataComponents.ENTITY_DATA).copyTagWithoutId();
			if (creature instanceof Parrot parrot) {
				parrots.add(parrot.getVariant());
				if (held.getIntOr("Variant", -1) != parrot.getVariant().getId()) return "a parrot came out another colour than the egg held";
			}
			hatched.add(type);
			creature.discard();
		}
		if (hatched.size() != 7) return "a trader's eggs held only " + hatched;
		return parrots.size() > 1 ? "" : "every parrot was " + parrots;
	}
}
