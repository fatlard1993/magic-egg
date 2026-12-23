package justfatlard.magic_egg.gametest;

import justfatlard.pandorical.gametest.LootFinds;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

import java.util.Map;

/** A cat brings home a bat, held in an egg, now and then, and what the game gives as often as ever. */
public final class CatBringsBat implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Smoke.full()) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			String wrong = world.getServer().computeOnServer(s -> wrong(s.overworld(), world.getConnection().getServerPlayer().blockPosition()));
			if (!wrong.isEmpty()) throw new AssertionError(wrong);
		}
		System.out.println("[magic-egg test] PASSED CatBringsBat");
	}

	private static String wrong(ServerLevel level, BlockPos at) {
		String wrong = LootFinds.wrong(level, at, BuiltInLootTables.CAT_MORNING_GIFT, Map.of("1 minecraft:bat_spawn_egg", 0.03), 20_000);
		if (!wrong.isEmpty()) return wrong;
		for (ItemStack given : LootFinds.rolls(level, at, BuiltInLootTables.CAT_MORNING_GIFT, 1_000)) {
			// Any bat egg says it is of a bat; only one holding a bat already keeps that bat's own data
			TypedEntityData<EntityType<?>> held = given.get(DataComponents.ENTITY_DATA);
			if (given.is(Items.BAT_SPAWN_EGG) && (held == null || held.copyTagWithoutId().isEmpty())) return "a cat's egg holds no bat: " + given;
		}
		return "";
	}
}
