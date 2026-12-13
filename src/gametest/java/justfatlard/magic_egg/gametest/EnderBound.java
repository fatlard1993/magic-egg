package justfatlard.magic_egg.gametest;

import justfatlard.magic_egg.MagicEggEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * An ender egg's spawn egg says it holds one animal: it glints, and it is called "Ender-Bound Cow",
 * or by the cow's own name with "Ender-Bound Cow" beneath. Placed again, an unnamed cow comes back
 * unnamed and a named one keeps its name.
 */
public final class EnderBound implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			String wrong = server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				BlockPos pos = connection.getServerPlayer().blockPosition();
				StringBuilder out = new StringBuilder();

				ItemStack plain = capture(level, pos, null);
				Component itemName = plain.get(DataComponents.ITEM_NAME);
				if (itemName == null || !itemName.getString().equals("Ender-Bound Cow")) out.append("unnamed egg is called ").append(plain.getHoverName().getString()).append("; ");
				if (plain.has(DataComponents.CUSTOM_NAME)) out.append("unnamed egg has a custom name; ");
				if (!Boolean.TRUE.equals(plain.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE))) out.append("unnamed egg does not glint; ");
				Cow placed = EntityTypes.COW.spawn(level, plain, null, pos, EntitySpawnReason.SPAWN_ITEM_USE, true, false);
				if (placed == null) out.append("unnamed egg placed nothing; ");
				else if (placed.hasCustomName()) out.append("unnamed cow came back named ").append(placed.getCustomName().getString()).append("; ");

				ItemStack named = capture(level, pos, "Bessie");
				if (!named.getHoverName().getString().equals("Bessie")) out.append("named egg is called ").append(named.getHoverName().getString()).append("; ");
				ItemLore lore = named.get(DataComponents.LORE);
				if (lore == null || lore.lines().size() != 1 || !lore.lines().getFirst().getString().equals("Ender-Bound Cow")) out.append("named egg's lore is ").append(lore).append("; ");
				Cow bessie = EntityTypes.COW.spawn(level, named, null, pos, EntitySpawnReason.SPAWN_ITEM_USE, true, false);
				if (bessie == null || !bessie.hasCustomName() || !bessie.getCustomName().getString().equals("Bessie")) out.append("named cow did not come back as Bessie; ");

				return out.toString();
			});
			if (!wrong.isEmpty()) throw new AssertionError(wrong);
		}
		System.out.println("[magic-egg test] PASSED EnderBound");
	}

	private static ItemStack capture(ServerLevel level, BlockPos pos, String name) {
		Cow cow = EntityTypes.COW.spawn(level, pos, EntitySpawnReason.COMMAND);
		if (name != null) cow.setCustomName(Component.literal(name));
		ItemStack egg = new ItemStack(Items.COW_SPAWN_EGG);
		MagicEggEntity.bind(level, cow, egg);
		cow.discard();
		return egg;
	}
}
