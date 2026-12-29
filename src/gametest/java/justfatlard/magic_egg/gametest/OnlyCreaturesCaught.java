package justfatlard.magic_egg.gametest;

import java.util.List;
import justfatlard.magic_egg.Main;
import justfatlard.magic_egg.MagicEggEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Both eggs take a cow, and leave a boat, a minecart and an ender dragon as they were. */
public final class OnlyCreaturesCaught implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				Vec3 at = world.getConnection().getServerPlayer().position().add(0, 30, 0);
				StringBuilder wrong = new StringBuilder();
				for (ItemStack egg : List.of(new ItemStack(Main.MAGIC_EGG_ITEM), new ItemStack(Main.ENDER_EGG_ITEM))) {
					Entity cow = add(level, EntityTypes.COW, at);
					hit(level, egg, cow, at);
					if (!cow.isRemoved() || lying(level, at) != 1) wrong.append(egg).append(" did not take a cow; ");
					clear(level, at);

					for (EntityType<?> type : List.of(EntityTypes.OAK_CHEST_BOAT, EntityTypes.CHEST_MINECART)) {
						Entity vehicle = add(level, type, at);
						((Container) vehicle).setItem(0, new ItemStack(Items.DIAMOND, 5));
						hit(level, egg, vehicle, at);
						if (vehicle.isRemoved() || lying(level, at) != 0) wrong.append(egg).append(" took ").append(type).append(", leaving ").append(lying(level, at)).append(" on the ground; ");
						vehicle.discard();
						clear(level, at);
					}

					EnderDragon dragon = (EnderDragon) add(level, EntityTypes.ENDER_DRAGON, at);
					for (var part : dragon.getSubEntities()) {
						// Its parts are where it is only once it has ticked.
						part.setPos(at);
						hit(level, egg, part, at);
					}
					if (dragon.isRemoved() || lying(level, at) != 0) wrong.append(egg).append(" left ").append(lying(level, at)).append(" things of one dragon; ");
					dragon.discard();
					clear(level, at);
				}
				if (!wrong.isEmpty()) throw new AssertionError(wrong.toString());
			});
		}
		System.out.println("[magic-egg test] PASSED OnlyCreaturesCaught");
	}

	private static Entity add(ServerLevel level, EntityType<?> type, Vec3 at) {
		Entity entity = type.create(level, EntitySpawnReason.COMMAND);
		entity.setPos(at);
		level.addFreshEntity(entity);
		return entity;
	}

	/** The egg landing on it, as its flight would have it land. */
	private static void hit(ServerLevel level, ItemStack egg, Entity target, Vec3 at) {
		try {
			var lands = MagicEggEntity.class.getDeclaredMethod("onHitEntity", EntityHitResult.class);
			lands.setAccessible(true);
			lands.invoke(new MagicEggEntity(level, at.x, at.y, at.z, egg.copy()), new EntityHitResult(target));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static int lying(ServerLevel level, Vec3 at) {
		return level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, 40, 40, 40)).size();
	}

	private static void clear(ServerLevel level, Vec3 at) {
		level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, 40, 40, 40)).forEach(Entity::discard);
	}
}
