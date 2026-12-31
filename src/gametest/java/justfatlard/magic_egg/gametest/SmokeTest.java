package justfatlard.magic_egg.gametest;

import justfatlard.magic_egg.Main;
import justfatlard.pandorical.gametest.CreativePlacing;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;

/**
 * This mod loads, its mixins bind, and a world comes up with it installed.
 *
 * <p>Nothing is asserted beyond getting there, and getting there proves most of it: a mixin that no
 * longer applies refuses the mod outright, a registration that throws takes the client down, and a
 * datapack that will not parse fails the world. Anything this mod can only be caught doing with a
 * player in hand belongs in the body of {@link Smoke#run}, added here when there is something
 * worth watching for.
 */
public final class SmokeTest implements FabricClientGameTest {
	private static final String MOD_ID = "magic-egg-justfatlard";

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, "magic-egg-justfatlard", session -> {
			CreativePlacing.check(session, MOD_ID)
				.after(CreativeModeTabs.COMBAT, Items.BLUE_EGG, Main.MAGIC_EGG_ITEM, Main.ENDER_EGG_ITEM)
				.verify();
		});
	}
}
