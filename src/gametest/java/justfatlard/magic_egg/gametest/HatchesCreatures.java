package justfatlard.magic_egg.gametest;

import justfatlard.magic_egg.MagicEggEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/** A miss's random hatch, drawn many times over: a living creature every time, never a boat or a minecart. */
public final class HatchesCreatures implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runOnServer(server -> {
				RandomSource random = RandomSource.create(7);
				for (int draw = 0; draw < 2000; draw++) {
					Entity hatched = MagicEggEntity.randomMob(server.overworld(), random);
					if (hatched == null) throw new AssertionError("draw " + draw + " hatched nothing");
					if (!(hatched instanceof Mob)) throw new AssertionError("draw " + draw + " hatched a " + hatched.getType());
					hatched.discard();
				}
			});
		}
		System.out.println("[magic-egg test] PASSED HatchesCreatures");
	}
}
