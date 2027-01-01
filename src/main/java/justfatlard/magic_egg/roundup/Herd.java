package justfatlard.magic_egg.roundup;

import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

/**
 * Every mob a round-up lets loose, how often each turns up and what it is worth once banked: the one
 * table the game scores by. Anything else caught in the arena, a hatched chicken included, is worth
 * {@link #UNLISTED}.
 *
 * <p>The monsters are the ones the sun does not burn, since the field is played by day.
 */
public final class Herd {
	private Herd() {}

	/** One kind: its points, and its weight among the field's draws. */
	public record Kind(EntityType<?> type, int points, int weight, boolean monster) {}

	public static final int UNLISTED = 1;

	public static final List<Kind> ALL = List.of(
		new Kind(EntityTypes.CHICKEN, 1, 6, false),
		new Kind(EntityTypes.PIG, 1, 6, false),
		new Kind(EntityTypes.SHEEP, 1, 6, false),
		new Kind(EntityTypes.COW, 1, 6, false),
		new Kind(EntityTypes.RABBIT, 2, 4, false),
		new Kind(EntityTypes.GOAT, 2, 3, false),
		new Kind(EntityTypes.ARMADILLO, 2, 2, false),
		new Kind(EntityTypes.HORSE, 2, 2, false),
		new Kind(EntityTypes.DONKEY, 2, 2, false),
		new Kind(EntityTypes.LLAMA, 2, 2, false),
		new Kind(EntityTypes.FOX, 5, 2, false),
		new Kind(EntityTypes.CAMEL, 3, 1, false),
		new Kind(EntityTypes.OCELOT, 4, 1, false),
		new Kind(EntityTypes.MOOSHROOM, 4, 1, false),
		new Kind(EntityTypes.PARROT, 4, 1, false),
		new Kind(EntityTypes.PANDA, 5, 1, false),
		new Kind(EntityTypes.SNIFFER, 6, 1, false),
		// Never let loose on the field: one that flies in out of a cave, or is fished out of the water, is worth the chase.
		new Kind(EntityTypes.BAT, 6, 0, false),
		new Kind(EntityTypes.AXOLOTL, 4, 0, false),
		new Kind(EntityTypes.HUSK, 2, 4, true),
		new Kind(EntityTypes.SPIDER, 3, 3, true),
		new Kind(EntityTypes.CREEPER, 3, 2, true),
		new Kind(EntityTypes.WITCH, 5, 1, true));

	/** What a mob of this kind is worth banked. */
	public static int points(EntityType<?> type) {
		for (Kind kind : ALL) if (kind.type() == type) return kind.points();
		return UNLISTED;
	}

	/** A kind drawn by weight, monsters among them only when asked for. */
	public static Kind pick(RandomSource random, boolean monsters) {
		int total = 0;
		for (Kind kind : ALL) if (monsters || !kind.monster()) total += kind.weight();
		int roll = random.nextInt(total);
		for (Kind kind : ALL) {
			if (!monsters && kind.monster()) continue;
			roll -= kind.weight();
			if (roll < 0) return kind;
		}
		throw new IllegalStateException("the herd's weights do not add up");
	}
}
