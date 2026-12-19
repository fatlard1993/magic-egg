package justfatlard.magic_egg;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Someone else's say in a catch: whether a thrown egg may take this mob at all, and what becomes of
 * the spawn egg it leaves. The round-up game listens here, so a catch in its arena goes through the
 * same throw as any other.
 */
public final class Catches {
	private Catches() {}

	public interface Listener {
		/** True keeps the mob where it is: the egg breaks on it as it would on a player. */
		default boolean refuses(ServerPlayer thrower, Entity mob) {
			return false;
		}

		/**
		 * The mob is caught and {@code spawnEgg} made from it, before the mob is gone. True means the
		 * listener has put the egg somewhere itself, and it is not dropped where the mob stood.
		 */
		default boolean caught(ServerPlayer thrower, Entity mob, ItemStack spawnEgg) {
			return false;
		}
	}

	private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

	public static void listen(Listener listener) {
		LISTENERS.add(listener);
	}

	static boolean refused(ServerPlayer thrower, Entity mob) {
		for (Listener listener : LISTENERS) {
			if (listener.refuses(thrower, mob)) return true;
		}
		return false;
	}

	static boolean taken(ServerPlayer thrower, Entity mob, ItemStack spawnEgg) {
		for (Listener listener : LISTENERS) {
			if (listener.caught(thrower, mob, spawnEgg)) return true;
		}
		return false;
	}
}
