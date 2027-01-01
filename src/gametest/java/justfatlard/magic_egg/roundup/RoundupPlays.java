package justfatlard.magic_egg.roundup;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import justfatlard.magic_egg.Main;
import justfatlard.magic_egg.MagicEggEntity;
import java.util.Set;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.pandorical.gametest.Smoke;
import justfatlard.pandorical.notice.Notices;
import justfatlard.pvp_dimensions.api.GameRun;
import justfatlard.pvp_dimensions.arena.Arena;
import justfatlard.pvp_dimensions.arena.Arenas;
import justfatlard.pvp_dimensions.arena.Games;
import justfatlard.pvp_dimensions.arena.Goals;
import justfatlard.pvp_dimensions.preset.Preset;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A round-up played through: the field fills, a panda is caught with a real magic egg and only
 * carried, let out in the wrong place it is refused, let out in the player's own pen it is banked,
 * a banked panda cannot be caught again nor wander off, and when time runs out the most points win.
 */
public final class RoundupPlays implements FabricClientGameTest {
	private static final int PANDA = 5;

	@Override
	public void runTest(ClientGameTestContext context) {
		// Its own world rather than Smoke.run's, which keeps the connection the docs' picture is taken through.
		if (!Smoke.full()) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			world.getServer().waitFor(server -> PandoricalApi.isAvailable(connection.getServerPlayer()));
			Play session = new Play(context, world, connection);
			AtomicReference<String> arenaId = new AtomicReference<>();
			AtomicReference<BlockPos> hemmed = new AtomicReference<>();
			session.onServer(server -> {
				Roundup game = (Roundup) Games.game(Roundup.ID);
				check(game != null, "the round-up is not among the games: " + Games.games());
				Preset preset = Games.kind(game);
				check(preset.game.equals(Roundup.ID) && !preset.pvp, "the starting preset was not read: " + preset.game + ", pvp " + preset.pvp);
				preset.waitingRoom = false;
				preset.rounds = 2;
				preset.settings.put(Roundup.MOBS.key(), "8");
				Arenas.Pending pending = Arenas.start(server, session.player(), "roundup-test", preset,
					new Arenas.Start(Arenas.Invite.NOBODY, List.of(), false, true), complaint -> {
						throw new AssertionError("the arena would not start: " + complaint);
					});
				check(pending != null, "no arena");
			});
			waitFor(session, server -> {
				Arena arena = Arenas.of(session.player());
				if (arena == null || arena.phase != Arena.Phase.LIVE || pen(arena, session.player()) == null) return false;
				arenaId.set(arena.id);
				return true;
			}, 2400, "the round-up never went live with a pen for the player");

			session.onServer(server -> {
				Roundup.Pen pen = pen(arena(server, arenaId.get()), session.player());
				double away = Math.sqrt(session.player().blockPosition().distSqr(pen.middle));
				check(away <= Roundup.REACH + 6, "the player was set down " + (int) away + " blocks from their own pen");
			});
			waitFor(session, server -> field(server, arenaId.get()) >= 8, 200, "the field never filled to 8 mobs");

			// A catch with a real egg, through the mod's own throw: carried, not banked.
			AtomicReference<Panda> panda = new AtomicReference<>();
			session.onServer(server -> {
				ServerPlayer player = session.player();
				check(player.getInventory().countItem(Main.MAGIC_EGG_ITEM) > 0, "the kit gave no magic eggs");
				ServerLevel level = (ServerLevel) player.level();
				Panda caught = EntityTypes.PANDA.spawn(level, player.blockPosition().offset(4, 0, 0), EntitySpawnReason.COMMAND);
				check(caught != null, "no panda");
				caught.setNoAi(true);
				panda.set(caught);
				throwAt(player, caught);
			});
			waitFor(session, server -> panda.get().isRemoved(), 100, "the egg never caught the panda");
			session.onServer(server -> {
				ServerPlayer player = session.player();
				check(player.getInventory().countItem(Items.PANDA_SPAWN_EGG) == 1, "the panda's egg did not go to its catcher");
				check(Roundup.carried(player) == PANDA, "a panda is carried as " + Roundup.carried(player));
				String status = Goals.status(arena(server, arenaId.get()), player.getUUID());
				check(("Carrying " + PANDA + ", banked 0").equals(status), "the status reads " + status);
			});

			// Out in the field it is refused; in the player's own pen it is banked and stays.
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel level = (ServerLevel) player.level();
				Roundup.Pen pen = pen(arena(server, arenaId.get()), player);
				hold(player, Items.PANDA_SPAWN_EGG);
				BlockPos away = pen.middle.offset(0, -1, Roundup.REACH + 6);
				check(click(player, level, away) == InteractionResult.FAIL, "an egg let out in the field was not refused");
				check(player.getInventory().countItem(Items.PANDA_SPAWN_EGG) == 1, "the refused egg was used up");
				check(click(player, level, pen.middle.offset(1, -1, 1)).consumesAction(), "the pen did not take the panda");
				check(player.getInventory().countItem(Items.PANDA_SPAWN_EGG) == 0, "the banked egg was not used up");
				check(pen.banked == PANDA, "the pen banked " + pen.banked);
				String status = Goals.status(arena(server, arenaId.get()), player.getUUID());
				check(("Carrying 0, banked " + PANDA).equals(status), "after banking the status reads " + status);
				List<Panda> penned = level.getEntitiesOfClass(Panda.class, new AABB(pen.middle).inflate(Roundup.REACH + 1),
					mob -> mob.entityTags().contains(Roundup.PENNED));
				check(penned.size() == 1, "the pen holds " + penned.size() + " banked pandas");
				panda.set(penned.getFirst());
			});
			if (Pictures.wanted()) shoot(session);
			session.onServer(server -> throwAt(session.player(), panda.get()));
			session.waitTicks(40);
			session.onServer(server -> {
				check(!panda.get().isRemoved(), "a banked panda was caught again");
				Roundup.Pen pen = pen(arena(server, arenaId.get()), session.player());
				panda.get().teleportTo(pen.middle.getX() + 12.5, pen.middle.getY(), pen.middle.getZ() + 0.5);
			});
			waitFor(session, server -> pen(arena(server, arenaId.get()), session.player()).inside(panda.get()), 80,
				"a banked panda that got out was not brought back");

			check(Herd.points(EntityTypes.RABBIT) == 2, "a rabbit is worth " + Herd.points(EntityTypes.RABBIT));
			check(Herd.points(EntityTypes.AXOLOTL) == 4, "an axolotl is worth " + Herd.points(EntityTypes.AXOLOTL));
			// With water on every side of it: out on the field all the same.
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel level = (ServerLevel) player.level();
				GameRun run = ((Roundup) Games.game(Roundup.ID)).run(arenaId.get());
				Roundup.Pen pen = pen(arena(server, arenaId.get()), player);
				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos out = pen.middle.relative(side, Roundup.REACH + 2).below();
					level.setBlockAndUpdate(out, Blocks.WATER.defaultBlockState());
				}
				player.teleportTo(level, pen.middle.getX() + 0.5, pen.middle.getY(), pen.middle.getZ() + 0.5, Set.of(), 0, 0, true);
				hemmed.set(run.center());
			});
			waitFor(session, server -> !pen(arena(server, arenaId.get()), session.player()).inside(session.player()), 60,
				"a player in a pen with no room beside it was left in there");
			session.onServer(server -> {
				ServerPlayer player = session.player();
				Roundup.Pen pen = pen(arena(server, arenaId.get()), player);
				check(Math.sqrt(player.blockPosition().distSqr(hemmed.get())) <= 3, "with no room beside the pen they were set down at " + player.position() + ", the middle is " + hemmed.get());
				for (Direction side : Direction.Plane.HORIZONTAL) player.level().setBlockAndUpdate(pen.middle.relative(side, Roundup.REACH + 2).below(), Blocks.GRASS_BLOCK.defaultBlockState());
			});

			// A banked camel clicked over the fence takes nobody in with it.
			AtomicReference<Camel> camel = new AtomicReference<>();
			session.onServer(server -> {
				ServerPlayer player = session.player();
				ServerLevel level = (ServerLevel) player.level();
				Roundup.Pen pen = pen(arena(server, arenaId.get()), player);
				Camel banked = EntityTypes.CAMEL.create(level, EntitySpawnReason.COMMAND);
				Vec3 middle = Vec3.atBottomCenterOf(pen.middle);
				banked.snapTo(middle.x, middle.y, middle.z + 1.4, 0, 0);
				banked.setNoAi(true);
				banked.addTag(Roundup.PENNED);
				banked.addTag(Roundup.PEN + pen.side);
				level.addFreshEntity(banked);
				camel.set(banked);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Main.MAGIC_EGG_ITEM));
				aim(player, middle.add(0, 0, 4), middle.add(0, 1.6, 1.4));
			});
			session.waitTicks(10);
			context.getInput().pressKey(options -> options.keyUse);
			for (int tick = 0; tick < 10; tick++) {
				session.waitTicks(1);
				session.onServer(server -> check(session.player().getVehicle() == null, "a banked camel was ridden into the pen"));
			}
			// However somebody gets in, they are let out.
			session.onServer(server -> {
				camel.get().discard();
				Vec3 middle = Vec3.atBottomCenterOf(pen(arena(server, arenaId.get()), session.player()).middle);
				session.player().teleportTo((ServerLevel) session.player().level(), middle.x + 1, middle.y, middle.z + 1, Set.of(), 0, 0, true);
			});
			waitFor(session, server -> !pen(arena(server, arenaId.get()), session.player()).inside(session.player()), 60,
				"a player in a pen was left in there");
			session.waitTicks(5);
			session.onServer(server -> {
				Roundup.Pen pen = pen(arena(server, arenaId.get()), session.player());
				ServerPlayer player = session.player();
				check(!pen.holds(player.blockPosition()) && player.onGround() && Math.sqrt(player.blockPosition().distSqr(pen.middle)) <= Roundup.REACH + 4,
					"let out of the pen to " + player.position() + ", and it stands at " + pen.middle);
			});

			// Time's up: the only pen with points wins.
			session.onServer(server -> {
				Roundup game = (Roundup) Games.game(Roundup.ID);
				GameRun run = game.run(arenaId.get());
				check(run != null, "the game has no run for its arena");
				check(game.timeUp(run), "time ran out with " + PANDA + " banked and nobody crowned");
			});
			// The break between rounds goes by the clock, which a count of ticks can outrun: cut short.
			waitFor(session, server -> arena(server, arenaId.get()).closesAt != 0, 100, "no break followed the first round");
			session.onServer(server -> arena(server, arenaId.get()).closesAt = 1);
			// The second round starts afresh: a new pen, nothing banked in it, the last round's herd gone.
			waitFor(session, server -> {
				Arena arena = arena(server, arenaId.get());
				return arena != null && arena.round == 2 && arena.phase == Arena.Phase.LIVE && arena.closesAt == 0
					&& pen(arena, session.player()) != null;
			}, 900, "the second round never started with a pen for the player");
			session.onServer(server -> {
				Roundup.Pen pen = pen(arena(server, arenaId.get()), session.player());
				check(pen.banked == 0, "the second round's pen starts with " + pen.banked + " banked");
				check(panda.get().isRemoved(), "the first round's banked panda is still about");
				ServerLevel level = (ServerLevel) session.player().level();
				int penned = level.getEntitiesOfClass(Mob.class, new AABB(pen.middle).inflate(64), mob -> mob.entityTags().contains(Roundup.PENNED)).size();
				check(penned == 0, penned + " banked mobs carried into the second round");
				check(!level.getBlockState(pen.middle.offset(Roundup.REACH, 0, 0)).isAir() || !level.getBlockState(pen.middle.offset(Roundup.REACH, 1, 0)).isAir(),
					"the second round's pen has no wall");
			});
			session.onServer(server -> {
				Arena arena = arena(server, arenaId.get());
				if (arena != null) Arenas.end(server, arena, "the test is done");
			});
			context.waitTicks(40);
		}
		// Closing a world while it is still coming out of a pause deadlocks the harness's tick lock.
		context.waitTicks(10);
		System.out.println("[magic-egg test] PASSED RoundupPlays");
	}

	/**
	 * The round-up page's picture: a round under way, seen from behind the player's pen with the
	 * banked panda in it and the field of loose mobs beyond, the scoreboard line in the corner.
	 * Moved by the server, not by /tp, which the arena takes for leaving and asks about first.
	 */
	private static void shoot(Play session) {
		AtomicReference<Vec3> back = new AtomicReference<>();
		session.onServer(server -> {
			ServerPlayer player = session.player();
			back.set(player.position());
			Roundup.Pen pen = pen(arena(server, arenaId(server, player)), player);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Main.MAGIC_EGG_ITEM, 12));
			// From the field side: the pen is set a few blocks in from the arena's edge, and standing
			// beyond it is standing outside. Aimed past the pen rather than at it, so the crosshair
			// sits on the field and not over the panda.
			aim(player, Vec3.atBottomCenterOf(pen.middle.offset(2, 4, Roundup.REACH + 6)), Vec3.atCenterOf(pen.middle.offset(-12, -1, -6)));
		});
		session.context().setScreen(() -> null);
		// Long enough for the catch's advancement toast to have gone.
		session.waitTicks(140);
		boolean hidden = session.context().computeOnClient(client -> client.gui.hud.isHidden());
		if (hidden) session.context().runOnClient(client -> client.gui.hud.toggle());
		// The round's own HUD is the point, but not the notice badge, which Pictures.stage would hold back.
		session.context().runOnClient(client -> holdBadge(true));
		Pictures.shoot(session.context(), session.connection(), "roundup");
		session.context().runOnClient(client -> holdBadge(false));
		if (hidden) session.context().runOnClient(client -> client.gui.hud.toggle());
		session.onServer(server -> {
			ServerPlayer player = session.player();
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			player.teleportTo(player.level(), back.get().x, back.get().y, back.get().z, Set.of(), player.getYRot(), player.getXRot(), true);
		});
	}

	/** Pandorical's client HUD is not on the tests' compile classpath, only at run time, so it is reached by name. */
	private static void holdBadge(boolean held) {
		try {
			Class.forName("justfatlard.pandorical.client.hud.HudRenderer")
				.getMethod("withhold", String.class, boolean.class).invoke(null, Notices.BADGE, held);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("could not hold back the notice badge", e);
		}
	}

	private static String arenaId(MinecraftServer server, ServerPlayer player) {
		Arena arena = Arenas.of(player);
		return arena == null ? "" : arena.id;
	}

	/** The player stood at one place and looking at another, from eye height. */
	private static void aim(ServerPlayer player, Vec3 from, Vec3 at) {
		double dx = at.x - from.x;
		double dy = at.y - (from.y + player.getEyeHeight());
		double dz = at.z - from.z;
		float yaw = (float) -Math.toDegrees(Math.atan2(dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		player.teleportTo((ServerLevel) player.level(), from.x, from.y, from.z, Set.of(), yaw, pitch, true);
	}

	/** A world with a player in it, for the length of the test. */
	private record Play(ClientGameTestContext context, TestSingleplayerContext world, TestServerConnection connection) {
		ServerPlayer player() { return connection.getServerPlayer(); }

		void waitTicks(int ticks) { context.waitTicks(ticks); }

		void onServer(java.util.function.Consumer<MinecraftServer> what) { world.getServer().runOnServer(what::accept); }
	}

	/** An egg dropped onto the mob from just above it, owned by the player, so the throw is the mod's own. */
	private static void throwAt(ServerPlayer player, Mob mob) {
		ServerLevel level = (ServerLevel) mob.level();
		MagicEggEntity egg = new MagicEggEntity(level, player, new ItemStack(Main.MAGIC_EGG_ITEM));
		egg.setPos(mob.getX(), mob.getBoundingBox().maxY + 1.0, mob.getZ());
		egg.setDeltaMovement(0, -0.8, 0);
		level.addFreshEntity(egg);
	}

	private static void hold(ServerPlayer player, net.minecraft.world.item.Item item) {
		int slot = player.getInventory().findSlotMatchingItem(new ItemStack(item));
		ItemStack stack = player.getInventory().getItem(slot).copy();
		player.getInventory().removeItemNoUpdate(slot);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static InteractionResult click(ServerPlayer player, ServerLevel level, BlockPos pos) {
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
		return player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
	}

	private static Roundup.Pen pen(Arena arena, ServerPlayer player) {
		Roundup game = (Roundup) Games.game(Roundup.ID);
		return arena == null || game == null ? null : game.pen(arena.id, player);
	}

	private static Arena arena(MinecraftServer server, String id) {
		for (Arena arena : Arenas.running(server)) if (arena.id.equals(id)) return arena;
		return null;
	}

	private static int field(MinecraftServer server, String id) {
		Arena arena = arena(server, id);
		if (arena == null) return 0;
		ServerLevel level = Arenas.level(server, arena);
		Roundup game = (Roundup) Games.game(Roundup.ID);
		GameRun run = game.run(id);
		if (level == null || run == null) return 0;
		BlockPos corner = run.at(0, level.getMinY(), 0);
		AABB ground = new AABB(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + run.width(), level.getMaxY(), corner.getZ() + run.width());
		return level.getEntitiesOfClass(Mob.class, ground, mob -> mob.entityTags().contains(Roundup.FIELD)).size();
	}

	private static void waitFor(Play session, Function<MinecraftServer, Boolean> done, int ticks, String otherwise) {
		for (int waited = 0; waited < ticks; waited += 5) {
			if (ask(session, done)) return;
			session.waitTicks(5);
		}
		if (!ask(session, done)) throw new AssertionError(otherwise);
	}

	private static <T> T ask(Play session, Function<MinecraftServer, T> question) {
		AtomicReference<T> answer = new AtomicReference<>();
		session.onServer(server -> answer.set(question.apply(server)));
		return answer.get();
	}

	private static void check(boolean holds, String otherwise) {
		if (!holds) throw new AssertionError(otherwise);
	}
}
