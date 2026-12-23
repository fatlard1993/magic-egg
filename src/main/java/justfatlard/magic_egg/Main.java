package justfatlard.magic_egg;

import justfatlard.pandorical.api.ItemRegistration;
import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main implements ModInitializer {
	public static final String MOD_ID = "magic-egg-justfatlard";
	private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final Identifier MAGIC_EGG_ID = Identifier.fromNamespaceAndPath(MOD_ID, "magic_egg");
	public static final Identifier ENDER_EGG_ID = Identifier.fromNamespaceAndPath(MOD_ID, "ender_egg");

	// These IDs must match the "trigger" fields in the advancement JSON files
	public static final String MOB_CAPTURE_TRIGGER_ID = MOD_ID + "/mob_capture";
	public static final String LAVA_CHICKEN_TRIGGER_ID = MOD_ID + "/lava_chicken";

	private static ResourceKey<Item> itemKeyOf(String name) {
		return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, name));
	}

	private static ResourceKey<EntityType<?>> entityKeyOf(String name) {
		return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, name));
	}

	public static final ResourceKey<Item> MAGIC_EGG_ITEM_KEY = itemKeyOf("magic_egg");
	public static final ResourceKey<Item> ENDER_EGG_ITEM_KEY = itemKeyOf("ender_egg");

	public static final ResourceKey<EntityType<?>> MAGIC_EGG_ENTITY_KEY = entityKeyOf("magic_egg");

	public static final EntityType<MagicEggEntity> MAGIC_EGG_ENTITY_TYPE = EntityType.Builder
		.<MagicEggEntity>of(MagicEggEntity::new, MobCategory.MISC)
		.sized(0.25F, 0.25F)
		.clientTrackingRange(4)
		.updateInterval(10)
		.build(MAGIC_EGG_ENTITY_KEY);

	public static final MagicEggItem MAGIC_EGG_ITEM = new MagicEggItem(
		new Item.Properties()
			.setId(MAGIC_EGG_ITEM_KEY)
			.stacksTo(16)
	);

	// Same item class and the same projectile: which of the two was thrown is read
	// back off the flying stack, so the pair needs no second entity type and no
	// second renderer.
	public static final MagicEggItem ENDER_EGG_ITEM = new MagicEggItem(
		new Item.Properties()
			.setId(ENDER_EGG_ITEM_KEY)
			.stacksTo(16)
	);

	public static final MobCaptureCriterion MOB_CAPTURE_CRITERION = Registry.register(
		BuiltInRegistries.TRIGGER_TYPES,
		Identifier.fromNamespaceAndPath(MOD_ID, "mob_capture"),
		new MobCaptureCriterion()
	);

	public static final MobCaptureCriterion LAVA_CHICKEN_CRITERION = Registry.register(
		BuiltInRegistries.TRIGGER_TYPES,
		Identifier.fromNamespaceAndPath(MOD_ID, "lava_chicken"),
		new MobCaptureCriterion()
	);

	@Override
	public void onInitialize() {
		// Guarded class load: EggQuestRegistration names village-quests types
		// directly, so it must not be touched when that mod is absent.
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("village-quests-justfatlard")) {
			justfatlard.magic_egg.integration.EggQuestRegistration.register();
		}

		// Register with Pandorical if available
		if (PandoricalApi.isAvailable()) {
			PandoricalApi.content().registerItem(MOD_ID + ":magic_egg", new ItemRegistration()
				.model(MOD_ID + ":item/magic_egg")
				.maxStackSize(16));
			PandoricalApi.content().registerItem(MOD_ID + ":ender_egg", new ItemRegistration()
				.model(MOD_ID + ":item/ender_egg")
				.maxStackSize(16));
			PandoricalApi.content().registerModAssets(MOD_ID);
		}

		// Register entity and item
		Registry.register(BuiltInRegistries.ENTITY_TYPE, MAGIC_EGG_ID, MAGIC_EGG_ENTITY_TYPE);
		PandoricalApi.registerEntityRenderer(MAGIC_EGG_ENTITY_TYPE, "thrown_item");
		Registry.register(BuiltInRegistries.ITEM, MAGIC_EGG_ID, MAGIC_EGG_ITEM);
		Registry.register(BuiltInRegistries.ITEM, ENDER_EGG_ID, ENDER_EGG_ITEM);
		Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE,
			Identifier.fromNamespaceAndPath(MOD_ID, "holding_creature"), HoldingCreatureFunction.CODEC);
		Finds.register();

		// Thrown like vanilla's eggs, so they follow them in Combat
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
			.register(output -> output.insertAfter(Items.BLUE_EGG, MAGIC_EGG_ITEM, ENDER_EGG_ITEM));

		LOGGER.info("Loaded Magic Egg mod (server-side with Pandorical)");
	}
}
