package justfatlard.magic_egg;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.codec.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * An item modifier, {@code magic-egg-justfatlard:holding_creature}: the item becomes an egg holding one
 * creature of {@code creatures}, made there and then as if an ender egg had caught it. Nothing at all
 * if the kind drawn has no spawn egg or cannot be made.
 */
public final class HoldingCreatureFunction extends LootItemConditionalFunction {
	public static final MapCodec<HoldingCreatureFunction> CODEC = RecordCodecBuilder.mapCodec(instance -> commonFields(instance)
		.and(RegistryCodecs.holderSet(Registries.ENTITY_TYPE).fieldOf("creatures").forGetter(function -> function.creatures))
		.apply(instance, HoldingCreatureFunction::new));

	private final HolderSet<EntityType<?>> creatures;

	private HoldingCreatureFunction(Optional<Holder<LootItemCondition>> condition, HolderSet<EntityType<?>> creatures) {
		super(condition);
		this.creatures = creatures;
	}

	@Override
	public MapCodec<HoldingCreatureFunction> codec() {
		return CODEC;
	}

	@Override
	protected ItemStack run(ItemStack stack, LootContext context) {
		EntityType<?> type = creatures.getRandomElement(context.getRandom()).map(Holder::value).orElse(null);
		if (type == null) return ItemStack.EMPTY;
		Holder<net.minecraft.world.item.Item> egg = SpawnEggItem.byId(type).orElse(null);
		ServerLevel level = context.getLevel();
		if (egg == null || !(type.create(level, EntitySpawnReason.SPAWN_ITEM_USE) instanceof Mob mob)) return ItemStack.EMPTY;
		// Where it stands decides its coat: a frog's by the climate, a cat's by the moon.
		Vec3 at = context.getOptional(LootContextParams.ORIGIN);
		if (at != null) mob.snapTo(at.x, at.y, at.z, 0, 0);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(mob.position())), EntitySpawnReason.SPAWN_ITEM_USE, null);
		ItemStack held = new ItemStack(egg);
		MagicEggEntity.bind(level, mob, held);
		return held;
	}

	@Override
	protected void validateCustom(ValidationContext context) {}
}
