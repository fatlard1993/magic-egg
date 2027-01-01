package justfatlard.magic_egg.roundup;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import justfatlard.magic_egg.Catches;
import justfatlard.magic_egg.Main;
import justfatlard.pvp_dimensions.api.ArenaGame;
import justfatlard.pvp_dimensions.api.GameRun;
import justfatlard.pvp_dimensions.api.Setting;
import justfatlard.pvp_dimensions.preset.TeamColors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Round-up: the arena's field fills with animals, and a few rarer ones, and everyone catches them
 * with magic eggs. A catch is only carried: it scores once its spawn egg is opened inside the
 * catcher's own pen, a fenced square in their colour, and the mob it lets out stays there. When the
 * time runs out, the side with the most points banked wins.
 *
 * <p>A game of PvP Dimensions, loaded only where that mod is, by its {@code pvp-dimensions-game}
 * entrypoint. The catch is the mod's own throw, heard through {@link Catches}: the egg goes straight
 * to the thrower rather than onto the grass for anyone to pick up, and a banked mob cannot be caught
 * again.
 */
public final class Roundup implements ArenaGame, Catches.Listener {
	public static final String ID = Main.MOD_ID + ":roundup";

	static final Setting.Number MOBS = new Setting.Number(Main.MOD_ID + ":mobs", "Mobs at once",
		"How many mobs roam the field; more are let loose as they are caught", 24, 4, 80, 4, "mobs");
	static final Setting.Toggle MONSTERS = new Setting.Toggle(Main.MOD_ID + ":monsters", "Monsters too",
		"Husks, spiders, creepers and witches in the mix, worth more and fighting back", false);

	/** Saved with the arena: each side's pen and what it has banked. */
	static final String PENS = Main.MOD_ID + ".pens";
	/** On every mob the game lets loose in the field. */
	static final String FIELD = Main.MOD_ID + ".field";
	/** On every banked mob, beside {@link #PEN} and its side. */
	static final String PENNED = Main.MOD_ID + ".penned";
	static final String PEN = Main.MOD_ID + ".pen.";

	/** A pen reaches this far from its middle: a fence round a floor five blocks square. */
	static final int REACH = 3;
	private static final int HEADROOM = 3;
	/** Magic eggs a player is topped up to, one every few seconds. */
	static final int EGGS = 16;
	private static final int EGG_EVERY = 4;
	/** Mobs let loose a second, so a big field fills over a few seconds rather than at once. */
	private static final int LOOSED_A_SECOND = 4;
	/** The first pens go east, west, south and north of the middle, then the corners between. */
	private static final int[][] SPOTS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};

	private static boolean listening;

	/** One side's pen: where it stands, its colour and what it has banked. */
	static final class Pen {
		final String side;
		final BlockPos middle;
		final int colour;
		int banked;

		Pen(String side, BlockPos middle, int colour, int banked) {
			this.side = side;
			this.middle = middle;
			this.colour = colour;
			this.banked = banked;
		}

		boolean holds(BlockPos pos) {
			return Math.abs(pos.getX() - middle.getX()) <= REACH && Math.abs(pos.getZ() - middle.getZ()) <= REACH
				&& pos.getY() >= middle.getY() - 2 && pos.getY() <= middle.getY() + HEADROOM;
		}

		boolean inside(Entity mob) {
			return Math.abs(mob.getX() - (middle.getX() + 0.5)) < REACH - 0.5 && Math.abs(mob.getZ() - (middle.getZ() + 0.5)) < REACH - 0.5
				&& Math.abs(mob.getY() - middle.getY()) < HEADROOM;
		}

		CompoundTag save() {
			CompoundTag tag = new CompoundTag();
			tag.putInt("x", middle.getX());
			tag.putInt("y", middle.getY());
			tag.putInt("z", middle.getZ());
			tag.putInt("colour", colour);
			tag.putInt("banked", banked);
			return tag;
		}

		static Pen load(String side, CompoundTag tag) {
			return new Pen(side, new BlockPos(tag.getIntOr("x", 0), tag.getIntOr("y", 0), tag.getIntOr("z", 0)),
				tag.getIntOr("colour", 0), tag.getIntOr("banked", 0));
		}
	}

	/** What a run keeps between its seconds: its pens, read back from its saved data after a restart. */
	private static final class State {
		GameRun run;
		final Map<String, Pen> pens = new LinkedHashMap<>();
		int seconds;

		State(GameRun run) {
			this.run = run;
		}
	}

	private final Map<String, State> states = new HashMap<>();

	public Roundup() {
		synchronized (Roundup.class) {
			if (listening) return;
			listening = true;
		}
		Catches.listen(this);
		// A horse or a camel clicked over the fence would carry its rider in, and there is no gate.
		UseEntityCallback.EVENT.register((player, level, hand, mob, hit) ->
			!level.isClientSide() && mob.entityTags().contains(PENNED) ? InteractionResult.FAIL : InteractionResult.PASS);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> states.clear());
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String name() {
		return "Round-up";
	}

	@Override
	public String icon() {
		return Main.MOD_ID + ":magic_egg";
	}

	@Override
	public String about() {
		return "Catch mobs with magic eggs and bring them home: a catch only scores once you let it out in your own pen";
	}

	@Override
	public List<Setting> settings() {
		return List.of(MOBS, MONSTERS);
	}

	// --- The run ---

	@Override
	public void begin(GameRun run) {
		State state = state(run);
		loose(run, state, run.number(MOBS));
	}

	@Override
	public void joined(GameRun run, ServerPlayer player) {
		State state = state(run);
		Pen pen = penFor(run, state, player);
		if (pen == null) return;
		String colour = TeamColors.of(pen.colour).name();
		run.title(player, colour + " pen", (pen.side.startsWith("team") ? "Your team's" : "Yours") + ", right beside you: let your catches out in it");
		player.sendSystemMessage(Component.literal((pen.side.startsWith("team") ? "Your team's pen" : "Your pen") + " is the "
			+ colour.toLowerCase() + " one, beside where you start. Let your catches out in it to bank them."));
	}

	/** Just outside the side's own pen, on the side facing the middle, so the first thing seen is whose it is. */
	@Override
	public @Nullable BlockPos home(GameRun run, ServerPlayer player) {
		Pen pen = penFor(run, state(run), player);
		return pen == null ? null : beside(run, pen);
	}

	private static BlockPos beside(GameRun run, Pen pen) {
		BlockPos middle = run.at(run.width() / 2, pen.middle.getY(), run.width() / 2);
		int dx = Integer.signum(middle.getX() - pen.middle.getX());
		int dz = Integer.signum(middle.getZ() - pen.middle.getZ());
		if (dx == 0 && dz == 0) dz = 1;
		return pen.middle.offset(dx * (REACH + 2), 0, dz * (REACH + 2));
	}

	@Override
	public void tick(GameRun run) {
		State state = state(run);
		state.seconds++;
		for (ServerPlayer player : run.players()) {
			letOut(run, state, player);
			if (penFor(run, state, player) == null) continue;
			if (state.seconds % EGG_EVERY == 0 && player.getInventory().countItem(Main.MAGIC_EGG_ITEM) < EGGS) {
				player.getInventory().add(new ItemStack(Main.MAGIC_EGG_ITEM));
			}
		}
		ServerLevel level = run.level();
		AABB ground = ground(run);
		int roaming = level.getEntitiesOfClass(Mob.class, ground, mob -> mob.entityTags().contains(FIELD)).size();
		loose(run, state, Math.min(LOOSED_A_SECOND, run.number(MOBS) - roaming));
		for (Mob mob : level.getEntitiesOfClass(Mob.class, ground, mob -> mob.entityTags().contains(PENNED))) {
			Pen pen = state.pens.get(sideOf(mob));
			if (pen == null || pen.inside(mob)) continue;
			mob.teleportTo(pen.middle.getX() + 0.5, pen.middle.getY(), pen.middle.getZ() + 0.5);
			mob.setDeltaMovement(0, 0, 0);
		}
	}

	/** Nobody can climb out of a pen, so whoever has got into one, however they did, is set down outside it. */
	private static void letOut(GameRun run, State state, ServerPlayer player) {
		if (player.isCreative() || player.isSpectator()) return;
		for (Pen pen : state.pens.values()) {
			if (!pen.inside(player)) continue;
			BlockPos out = beside(run, pen);
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (standing(run, state, out)) break;
				out = pen.middle.relative(side, REACH + 2);
			}
			// Hemmed in on every side: the middle of the field, where no pen is ever put.
			if (!standing(run, state, out)) out = run.center();
			player.stopRiding();
			player.teleportTo(run.level(), out.getX() + 0.5, floor(run.level(), out), out.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
			player.fallDistance = 0;
			player.sendOverlayMessage(Component.literal("Out of the pen: bank your catches from outside it"));
			return;
		}
	}

	private static int floor(ServerLevel level, BlockPos at) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
	}

	/** Dry ground about level with the pen, on the field and in nobody else's pen. */
	private static boolean standing(GameRun run, State state, BlockPos at) {
		BlockPos feet = at.atY(floor(run.level(), at));
		return Math.abs(feet.getY() - at.getY()) <= 2 && ground(run).contains(Vec3.atBottomCenterOf(feet))
			&& run.level().getFluidState(feet.below()).isEmpty() && state.pens.values().stream().noneMatch(pen -> pen.holds(feet));
	}

	@Override
	public InteractionResult useBlock(GameRun run, ServerPlayer player, BlockPos pos, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!(held.getItem() instanceof SpawnEggItem)) return InteractionResult.PASS;
		EntityType<?> type = TypedEntityData.getType(held);
		if (type == null) return InteractionResult.PASS;
		State state = state(run);
		Pen mine = penFor(run, state, player);
		Pen there = null;
		for (Pen pen : state.pens.values()) if (pen.holds(pos)) there = pen;
		if (there == null) {
			player.sendOverlayMessage(Component.literal("Let it out in your own pen to bank it"));
			return InteractionResult.FAIL;
		}
		if (there != mine) {
			player.sendOverlayMessage(Component.literal("That's the " + TeamColors.of(there.colour).name().toLowerCase() + " pen, not yours"));
			return InteractionResult.FAIL;
		}
		ServerLevel level = run.level();
		BlockPos spot = new BlockPos(
			Math.clamp(pos.getX(), mine.middle.getX() - REACH + 1, mine.middle.getX() + REACH - 1),
			mine.middle.getY(),
			Math.clamp(pos.getZ(), mine.middle.getZ() - REACH + 1, mine.middle.getZ() + REACH - 1));
		Entity mob = type.create(level, EntityType.createDefaultStackConfig(level, held, player), spot, EntitySpawnReason.SPAWN_ITEM_USE, false, false);
		if (mob == null) return InteractionResult.FAIL;
		pen(run, mob, mine);
		level.addFreshEntityWithPassengers(mob);
		held.consume(1, player);
		int points = Herd.points(type);
		mine.banked += points;
		save(run, state);
		level.playSound(null, spot, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
		// Above the hotbar and the banker's own, not chat: the scoreboard already shows every pen's total.
		player.sendOverlayMessage(Component.literal("Banked " + article(type) + ": +" + points + (points == 1 ? " point" : " points") + ", " + mine.banked + " in all"));
		return InteractionResult.SUCCESS;
	}

	@Override
	public @Nullable String status(GameRun run, ServerPlayer player) {
		Pen pen = state(run).pens.get(side(run, player));
		int banked = pen == null ? 0 : pen.banked;
		return "Carrying " + carried(player) + ", banked " + banked;
	}

	@Override
	public boolean timeUp(GameRun run) {
		State state = state(run);
		List<ServerPlayer> players = run.players();
		Pen best = null;
		boolean tied = false;
		for (Pen pen : state.pens.values()) {
			if (!pen.side.startsWith("team") && owner(pen, players) == null) continue;
			if (best == null || pen.banked > best.banked) {
				best = pen;
				tied = false;
			} else if (pen.banked == best.banked) {
				tied = true;
			}
		}
		run.tell("Final: " + tally(state, players));
		if (best == null || best.banked <= 0 || tied) return false;
		String how = "the most points banked: " + best.banked;
		if (best.side.startsWith("team")) run.winTeam(Integer.parseInt(best.side.substring(4)), how);
		else run.winPlayer(owner(best, players), how);
		return true;
	}

	/** Every pen still played for, most points first: whose it is and what it banked. */
	private static String tally(State state, List<ServerPlayer> players) {
		List<Pen> pens = new java.util.ArrayList<>();
		for (Pen pen : state.pens.values()) if (pen.side.startsWith("team") || owner(pen, players) != null) pens.add(pen);
		pens.sort((a, b) -> Integer.compare(b.banked, a.banked));
		List<String> lines = new java.util.ArrayList<>();
		for (Pen pen : pens) {
			String colour = TeamColors.of(pen.colour).name();
			String whose = pen.side.startsWith("team") ? colour + " team" : owner(pen, players).getName().getString() + " (" + colour.toLowerCase() + ")";
			lines.add(whose + " " + pen.banked);
		}
		return lines.isEmpty() ? "nothing banked" : String.join(", ", lines);
	}

	@Override
	public void end(GameRun run) {
		// The herd goes with the round, penned or loose, so a next round starts on an empty field.
		ServerLevel level = run.level();
		for (Mob mob : level.getEntitiesOfClass(Mob.class, ground(run),
				mob -> mob.entityTags().contains(FIELD) || mob.entityTags().contains(PENNED))) {
			mob.discard();
		}
		states.remove(run.id());
	}

	// --- Catching ---

	@Override
	public boolean refuses(ServerPlayer thrower, Entity mob) {
		if (!mob.entityTags().contains(PENNED)) return false;
		thrower.sendOverlayMessage(Component.literal("That one is banked already"));
		return true;
	}

	@Override
	public boolean caught(ServerPlayer thrower, Entity mob, ItemStack spawnEgg) {
		State state = playing(thrower);
		if (state == null) return false;
		int points = Herd.points(mob.getType());
		// A full pack leaves the egg where the mob stood, as any other catch does.
		if (!thrower.getInventory().add(spawnEgg)) return false;
		thrower.sendOverlayMessage(Component.literal("Caught " + article(mob.getType()) + ", worth " + points
			+ (points == 1 ? " point" : " points") + " once it's in your pen"));
		thrower.level().playSound(null, thrower.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 1.2F);
		return true;
	}

	/** The run this player is playing a round-up in, or null. */
	private @Nullable State playing(ServerPlayer player) {
		GameRun run = GameRun.of(player);
		return run == null ? null : states.get(run.id());
	}

	/** Points in the spawn eggs this player holds: caught, and not yet banked. */
	static int carried(ServerPlayer player) {
		int points = 0;
		var inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!(stack.getItem() instanceof SpawnEggItem)) continue;
			EntityType<?> type = TypedEntityData.getType(stack);
			if (type != null) points += Herd.points(type) * stack.getCount();
		}
		return points;
	}

	// --- The field ---

	/** Lets this many mobs loose on open ground, away from every pen. */
	private static void loose(GameRun run, State state, int count) {
		ServerLevel level = run.level();
		boolean monsters = run.toggle(MONSTERS);
		int width = run.width();
		for (int made = 0, tries = 0; made < count && tries < count * 8; tries++) {
			int x = run.at(0, 0, 0).getX() + 3 + level.getRandom().nextInt(Math.max(1, width - 6));
			int z = run.at(0, 0, 0).getZ() + 3 + level.getRandom().nextInt(Math.max(1, width - 6));
			if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos at = new BlockPos(x, y, z);
			if (!level.getBlockState(at.below()).getFluidState().isEmpty() || nearPen(state, at)) continue;
			Herd.Kind kind = Herd.pick(level.getRandom(), monsters);
			if (!(kind.type().create(level, EntitySpawnReason.EVENT) instanceof Mob mob)) continue;
			mob.snapTo(x + 0.5, y, z + 0.5, level.getRandom().nextFloat() * 360F, 0F);
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
			mob.setPersistenceRequired();
			mob.addTag(FIELD);
			// The arena turns away any monster that is not its own.
			if (kind.monster()) run.keep(mob);
			level.addFreshEntityWithPassengers(mob);
			made++;
		}
	}

	private static boolean nearPen(State state, BlockPos at) {
		for (Pen pen : state.pens.values()) {
			if (Math.abs(at.getX() - pen.middle.getX()) <= REACH + 2 && Math.abs(at.getZ() - pen.middle.getZ()) <= REACH + 2) return true;
		}
		return false;
	}

	/** Made a banked mob: kept, unhurt, and a monster kept still. */
	private static void pen(GameRun run, Entity mob, Pen pen) {
		mob.removeTag(FIELD);
		for (String tag : List.copyOf(mob.entityTags())) if (tag.startsWith(PEN)) mob.removeTag(tag);
		mob.addTag(PENNED);
		mob.addTag(PEN + pen.side);
		mob.setPermanentlyInvulnerable(true);
		if (mob instanceof Mob kept) {
			kept.setPersistenceRequired();
			if (kept.getType().getCategory() == MobCategory.MONSTER) {
				kept.setNoAi(true);
				run.keep(kept);
			}
		}
	}

	private static String sideOf(Entity mob) {
		for (String tag : mob.entityTags()) if (tag.startsWith(PEN)) return tag.substring(PEN.length());
		return "";
	}

	private static AABB ground(GameRun run) {
		BlockPos corner = run.at(0, run.level().getMinY(), 0);
		return new AABB(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + run.width(), run.level().getMaxY(), corner.getZ() + run.width());
	}

	// --- Pens ---

	private static String side(GameRun run, ServerPlayer player) {
		int team = run.team(player);
		return team >= 0 ? "team" + team : player.getStringUUID();
	}

	private static @Nullable ServerPlayer owner(Pen pen, List<ServerPlayer> players) {
		for (ServerPlayer player : players) if (player.getStringUUID().equals(pen.side)) return player;
		return null;
	}

	/** The player's side's pen, built the first time the side needs one; null where the ground has no room. */
	private @Nullable Pen penFor(GameRun run, State state, ServerPlayer player) {
		String side = side(run, player);
		Pen pen = state.pens.get(side);
		if (pen != null) return pen;
		int index = state.pens.size();
		int team = run.team(player);
		int colour = team >= 0 ? team : index;
		int[] spot = SPOTS[index % SPOTS.length];
		int middle = run.width() / 2;
		int out = Math.max(REACH + 2, middle - REACH - 6) * (spot[0] != 0 && spot[1] != 0 ? 7 : 10) / 10;
		BlockPos at = run.place("roundup_pen_" + side, middle + spot[0] * out, middle + spot[1] * out, REACH, HEADROOM, true);
		if (at == null) return null;
		pen = new Pen(side, at, colour, 0);
		build(run.level(), pen);
		state.pens.put(side, pen);
		save(run, state);
		return pen;
	}

	/** A fence round a floor in the side's colour, with a post of the colour at each corner. */
	private static void build(ServerLevel level, Pen pen) {
		BlockState wool = BuiltInRegistries.BLOCK.getValue(Identifier.parse(TeamColors.of(pen.colour).wool())).defaultBlockState();
		List<BlockPos> fences = new ArrayList<>();
		for (int dx = -REACH; dx <= REACH; dx++) {
			for (int dz = -REACH; dz <= REACH; dz++) {
				BlockPos at = pen.middle.offset(dx, 0, dz);
				boolean edgeX = Math.abs(dx) == REACH;
				boolean edgeZ = Math.abs(dz) == REACH;
				if (edgeX && edgeZ) {
					level.setBlockAndUpdate(at, wool);
					level.setBlockAndUpdate(at.above(), wool);
				} else if (edgeX || edgeZ) {
					level.setBlockAndUpdate(at, Blocks.OAK_FENCE.defaultBlockState());
					fences.add(at);
				} else {
					level.setBlockAndUpdate(at.below(), wool);
				}
			}
		}
		for (BlockPos at : fences) level.setBlock(at, Block.updateFromNeighbourShapes(level.getBlockState(at), level, at), Block.UPDATE_ALL);
	}

	// --- Saved ---

	/** The run's state, read back from its saved data the first time it is asked for after a restart. */
	private State state(GameRun run) {
		State state = states.computeIfAbsent(run.id(), id -> {
			State fresh = new State(run);
			CompoundTag pens = run.data().getCompoundOrEmpty(PENS);
			for (String side : pens.keySet()) fresh.pens.put(side, Pen.load(side, pens.getCompoundOrEmpty(side)));
			return fresh;
		});
		state.run = run;
		return state;
	}

	private static void save(GameRun run, State state) {
		CompoundTag pens = new CompoundTag();
		for (Pen pen : state.pens.values()) pens.put(pen.side, pen.save());
		run.data().put(PENS, pens);
	}

	/** The run, for the tests to play it through. */
	@Nullable GameRun run(String id) {
		State state = states.get(id);
		return state == null ? null : state.run;
	}

	@Nullable Pen pen(String id, ServerPlayer player) {
		State state = states.get(id);
		return state == null ? null : state.pens.get(side(state.run, player));
	}

	private static String article(EntityType<?> type) {
		String name = type.getDescription().getString().toLowerCase();
		return ("aeiou".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name;
	}
}
