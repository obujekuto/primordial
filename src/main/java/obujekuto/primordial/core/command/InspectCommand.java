package obujekuto.primordial.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.Danger;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.ModifierRolls;

/**
 * /primordial inspect, for every player: the enchantments on the held item with their values, or the modifiers of
 * the mob in view (within {@value #RANGE} blocks), its rarity and the danger where it stands.
 */
public final class InspectCommand {
	private static final double RANGE = 32;

	private InspectCommand() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("inspect").executes(InspectCommand::inspect);
	}

	private static int inspect(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		Mob mob = lookedAt(player);
		List<Component> lines = mob != null ? mob(mob) : item(player.getMainHandItem());
		if (lines.isEmpty()) {
			context.getSource().sendFailure(Component.literal("Look at a mob or hold an enchanted item"));
			return 0;
		}
		lines.forEach(line -> context.getSource().sendSuccess(() -> line, false));
		return lines.size();
	}

	private static Mob lookedAt(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1).scale(RANGE));
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
				entity -> entity instanceof Mob && !entity.isSpectator(), RANGE * RANGE);
		// not through walls
		return hit != null && player.hasLineOfSight(hit.getEntity()) ? (Mob) hit.getEntity() : null;
	}

	public static List<Component> mob(Mob mob) {
		MobData data = mob.getAttachedOrElse(PrimordialData.MOB, MobData.COMMON);
		var level = (net.minecraft.server.level.ServerLevel) mob.level();
		var pool = PrimordialConfig.get().mobModifiers();
		List<Component> lines = new java.util.ArrayList<>();
		lines.add(MobModifiers.nameplate(mob, data));
		lines.add(Component.literal(capitalized(data.rarity().getSerializedName())).withStyle(data.rarity().color())
				.append(Component.literal(" · Danger " + Math.round(Danger.at(level, mob.blockPosition()) * 100) + "%").withStyle(ChatFormatting.GRAY)));
		for (ModifierRoll roll : data.modifiers()) {
			ModifierDefinition modifier = pool.get(roll.id());
			if (modifier != null) {
				// the mob sheet's units follow the value: "7% of hit", "3 seconds"
				String value = modifier.unit().startsWith("%") ? Math.round(roll.value() * 100) + modifier.unit()
						: round(roll.value()) + " " + modifier.unit();
				lines.add(Component.literal(modifier.name() + (roll.rank() > 0 ? " " + ModifierRolls.roman(roll.rank()) : "")).withStyle(ChatFormatting.WHITE)
						.append(Component.literal("  " + value.replace(".0 ", " ")).withStyle(ChatFormatting.YELLOW))
						.append(Component.literal("  " + modifier.description()).withStyle(ChatFormatting.GRAY)));
			}
		}
		return lines;
	}

	public static List<Component> item(ItemStack stack) {
		var config = PrimordialConfig.get();
		int maxRank = config.enchanting().maxRank();
		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, stack.getEnchantments());
		List<Component> lines = new java.util.ArrayList<>();
		for (var entry : enchantments.entrySet()) {
			var id = entry.getKey().unwrapKey().orElseThrow().identifier();
			int rank = entry.getIntValue();
			ModifierDefinition modifier = id.getNamespace().equals(Primordial.MOD_ID)
					? config.itemModifiers().getOrDefault(id.getPath(), config.vanillaEnchants().get(id.getPath())) : null;
			Component name = net.minecraft.world.item.enchantment.Enchantment.getFullname(entry.getKey(), rank);
			lines.add(modifier == null ? name : line(name, modifier, modifier.value(rank, maxRank)));
		}
		return lines;
	}

	/** "Sharpness X  +4 Damage", then what it does in gray. */
	private static Component line(Component name, ModifierDefinition modifier, double value) {
		MutableComponent line = name.copy().withStyle(ChatFormatting.WHITE);
		if (modifier.unit() != null && !modifier.unit().isEmpty()) {
			line.append(Component.literal("  " + ModifierRolls.format(round(value), modifier.unit())).withStyle(ChatFormatting.YELLOW));
		}
		return line.append(Component.literal("  " + modifier.description()).withStyle(ChatFormatting.GRAY));
	}

	private static double round(double value) {
		return Math.round(value * 1000) / 1000.0;
	}

	private static String capitalized(String word) {
		return Character.toUpperCase(word.charAt(0)) + word.substring(1);
	}
}
