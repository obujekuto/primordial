package obujekuto.primordial;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.HashedPatchMap;
import net.minecraft.network.HashedStack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.HashOps;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.GameType;
import obujekuto.primordial.food.FoodTooltip;

/** Food tooltips: what clients are sent, and that the server's own stacks stay plain. */
public class FoodGameTest {
	private static <T> T sent(GameTestHelper helper, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, T value) {
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
		codec.encode(buffer, value);
		return codec.decode(buffer);
	}

	/** Icons a tooltip row has, and the amount narrators read. */
	private static List<String> rows(ItemStack stack) {
		return stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream().map(line -> line.getSiblings().size() + ": " + line.getString()).toList();
	}

	@GameTest
	public void clientsSeeWhatFoodRestores(GameTestHelper helper) {
		ItemStack beef = new ItemStack(Items.COOKED_BEEF, 3);
		ItemStack seen = sent(helper, ItemStack.OPTIONAL_STREAM_CODEC, beef);
		helper.assertValueEqual(rows(seen), List.of("3: 6 hunger", "5: 10 saturation"), Component.literal("cooked beef from food.json"));
		helper.assertValueEqual(seen.get(DataComponents.FOOD).nutrition(), 6, Component.literal("the food component AppleSkin reads"));
		helper.assertTrue(beef.getComponentsPatch().isEmpty(), Component.literal("the server's stack stays plain"));

		helper.assertValueEqual(rows(sent(helper, ItemStack.OPTIONAL_STREAM_CODEC, new ItemStack(Items.GOLDEN_APPLE))),
				List.of("3: 5 hunger", "5: 10 saturation"), Component.literal("golden apple"));
		helper.assertValueEqual(rows(sent(helper, ItemStack.OPTIONAL_STREAM_CODEC, new ItemStack(Items.CAKE))),
				List.of("4: 5 hunger ×7", "3: 3 saturation ×7"), Component.literal("cake, per slice"));
		helper.assertValueEqual(rows(sent(helper, ItemStack.OPTIONAL_STREAM_CODEC, new ItemStack(Items.RABBIT_STEW))),
				List.of("5: 10 hunger", "7: 14 saturation"), Component.literal("rabbit stew"));
		helper.assertTrue(rows(sent(helper, ItemStack.OPTIONAL_STREAM_CODEC, new ItemStack(Items.STONE))).isEmpty(), Component.literal("stone is no food"));
		helper.assertValueEqual(sent(helper, SlotDisplay.STREAM_CODEC, new SlotDisplay.ItemStackSlotDisplay(new ItemStackTemplate(Items.BREAD)))
				instanceof SlotDisplay.ItemStackSlotDisplay result ? rows(result.stack().create()) : null,
				List.of("3: 5 hunger", "3: 6 saturation"), Component.literal("bread in the recipe book"));
		helper.succeed();
	}

	@GameTest
	public void clicksOnFoodMatch(GameTestHelper helper) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(HashOps.CRC32C_INSTANCE);
		HashedPatchMap.HashGenerator hasher = component -> component.encodeValue(ops).getOrThrow().asInt();
		for (var item : List.of(Items.APPLE, Items.COOKED_BEEF, Items.CAKE, Items.RABBIT_STEW, Items.GOLDEN_APPLE)) {
			ItemStack stack = new ItemStack(item);
			HashedStack clicked = HashedStack.create(sent(helper, ItemStack.OPTIONAL_STREAM_CODEC, stack), hasher);
			helper.assertTrue(clicked.matches(stack, hasher), Component.literal(item + " needs no resend"));
		}
		helper.succeed();
	}

	@GameTest
	public void creativeFoodStaysPlain(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.CREATIVE);
		ItemStack named = new ItemStack(Items.COOKED_BEEF);
		named.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Grandma's"))));
		for (ItemStack stack : List.of(new ItemStack(Items.COOKED_BEEF), new ItemStack(Items.CAKE), new ItemStack(Items.RABBIT_STEW), named)) {
			ItemStack seen = sent(helper, ItemStack.OPTIONAL_STREAM_CODEC, stack);
			player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(36, seen));
			ItemStack held = player.getInventory().getItem(0);
			helper.assertTrue(ItemStack.isSameItemSameComponents(held, stack), Component.literal(stack + " came back as " + held.getComponentsPatch()));
		}
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void foodFromTheCreativeMenuIsSentBack(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.CREATIVE);
		SurefootedGameTest.sent(player);
		player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(36, new ItemStack(Items.BREAD)));
		helper.assertTrue(SurefootedGameTest.sent(player).stream().anyMatch(FoodGameTest::isBread), Component.literal("bread without a tooltip is sent back"));
		player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(36, FoodTooltip.shown(new ItemStack(Items.BREAD))));
		helper.assertFalse(SurefootedGameTest.sent(player).stream().anyMatch(FoodGameTest::isBread), Component.literal("bread with one is not"));
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void onlyGoldenDandelionsMakeSaturationStew(GameTestHelper helper) {
		var recipes = helper.getLevel().recipeAccess();
		for (String flower : List.of("golden_dandelion", "dandelion", "blue_orchid", "oxeye_daisy")) {
			boolean craftable = recipes.byKey(ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace("suspicious_stew_from_" + flower))).isPresent();
			helper.assertValueEqual(craftable, flower.equals("golden_dandelion") || flower.equals("oxeye_daisy"), Component.literal("stew from " + flower));
		}
		var registries = helper.getLevel().registryAccess();
		VillagerTrade trade = registries.lookupOrThrow(Registries.VILLAGER_TRADE).getValueOrThrow(
				ResourceKey.create(Registries.VILLAGER_TRADE, Identifier.withDefaultNamespace("farmer/4/emerald_suspicious_stew")));
		String sold = VillagerTrade.CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), trade).getOrThrow().toString();
		helper.assertTrue(sold.contains("night_vision") && !sold.contains("saturation"), Component.literal("farmers sell " + sold));
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		for (var flower : List.of(Items.DANDELION, Items.BLUE_ORCHID, Items.GOLDEN_DANDELION)) {
			var cow = helper.spawnWithNoFreeWill(EntityTypes.MOOSHROOM, new BlockPos(1, 2, 1));
			cow.setComponent(DataComponents.MOOSHROOM_VARIANT, MushroomCow.Variant.BROWN);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(flower));
			cow.mobInteract(player, InteractionHand.MAIN_HAND);
			helper.assertValueEqual(player.getMainHandItem().isEmpty(), flower == Items.GOLDEN_DANDELION, Component.literal("mooshroom eats " + flower));
			cow.discard();
		}
		player.discard();
		helper.succeed();
	}

	private static boolean isBread(Object packet) {
		return packet instanceof net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket slot && slot.getItem().is(Items.BREAD);
	}
}
