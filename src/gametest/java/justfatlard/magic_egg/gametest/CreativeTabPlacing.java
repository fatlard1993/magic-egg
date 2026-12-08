package justfatlard.magic_egg.gametest;

import justfatlard.magic_egg.Main;
import justfatlard.pandorical.gametest.CreativePlacing;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;

/** The magic and ender eggs sit in Combat straight after vanilla's blue egg, the last of its thrown eggs. */
public final class CreativeTabPlacing implements FabricClientGameTest {
	private static final String MOD_ID = "magic-egg-justfatlard";

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, MOD_ID, session -> CreativePlacing.check(session, MOD_ID)
			.after(CreativeModeTabs.COMBAT, Items.BLUE_EGG, Main.MAGIC_EGG_ITEM, Main.ENDER_EGG_ITEM)
			.verify());
		System.out.println("[magic-egg test] PASSED CreativeTabPlacing");
	}
}
