package io.github.jmcjm.bte.shared.rules;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Dynamic;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One item of the {@code ItemsToAdd…} and {@code ItemsToRemove…} settings.
 *
 * @param stack the item with its components, once
 * @param items the kinds of item it stands for when it is removed; more than one for a 1.12.2 item with any data value
 * @param isOfAnyDamage whether the damage of an item does not matter when it is removed
 */
public record RuleItem(ItemStack stack, Set<Item> items, int amount, boolean isOfAnyDamage) {

    /** The data version of Minecraft 1.12.2, from which the game's own converter starts. */
    private static final int VERSION_1_12_2 = 1343;
    private static final int LAST_DATA_VALUE = 15;
    private static final int PARAMETERS_1_12_2 = 4;
    private static final int MAX_STACKS = 100;

    /** Reads such as {@code { "bread", "5" }, { "stone", "1", "3", "{nbt}" }}. An item with a mistake is left out and logged. */
    static List<RuleItem> parse(String text, String where, HolderLookup.Provider registries) {
        List<RuleItem> items = new ArrayList<>();
        for (List<String> parameters : split(text)) {
            try {
                items.add(read(parameters, registries));
            } catch (CommandSyntaxException | IllegalArgumentException e) {
                BTELog.warn("{}: the item {} is left out: {}", where, parameters, e.getMessage());
            }
        }
        if (items.isEmpty() && !text.isBlank()) {
            BTELog.warn("{} has no item that BTE can read: {}", where, text);
        }
        return items;
    }

    /** The texts in quotes, by the braces around them. 1.12.2 ignored the braces and took four texts for each item. */
    private static List<List<String>> split(String text) {
        List<List<String>> groups = new ArrayList<>();
        List<String> group = new ArrayList<>();
        StringBuilder quoted = null;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted != null && c == '\\' && i + 1 < text.length()) {
                quoted.append(text.charAt(++i));
            } else if (c == '"') {
                if (quoted != null) group.add(quoted.toString());
                quoted = quoted == null ? new StringBuilder() : null;
            } else if (quoted != null) {
                quoted.append(c);
            }
            if (quoted == null && !group.isEmpty() && (c == '}' || group.size() == PARAMETERS_1_12_2)) {
                groups.add(group);
                group = new ArrayList<>();
            }
        }
        if (!group.isEmpty()) groups.add(group);
        return groups;
    }

    private static RuleItem read(List<String> parameters, HolderLookup.Provider registries) throws CommandSyntaxException {
        String name = parameters.getFirst().trim();
        int amount = parameters.size() < 2 ? 1 : Integer.parseInt(parameters.get(1).trim());
        // A data value or NBT comes from 1.12.2, where some names meant another item: melon was the slice.
        if (parameters.size() > 2) {
            String data = parameters.get(2).trim();
            String nbt = parameters.size() < PARAMETERS_1_12_2 ? "" : parameters.get(3).trim();
            return from1122(name, amount, data.isEmpty() ? 0 : Integer.parseInt(data), nbt, registries);
        }
        try {
            StringReader reader = new StringReader(name);
            ItemStack stack = new ItemParser(registries).parse(reader).createItemStack(1);
            if (reader.canRead()) throw new IllegalArgumentException("unexpected \"" + reader.getRemaining() + "\"");
            return new RuleItem(stack, Set.of(stack.getItem()), amount, !name.contains("damage="));
        } catch (CommandSyntaxException e) {
            if (name.contains("[")) throw e;
            ItemStack old = convert(name, 0, "", registries);
            if (old == null) throw e;
            return new RuleItem(old, Set.of(old.getItem()), amount, true);
        }
    }

    private static RuleItem from1122(String name, int amount, int data, String nbt, HolderLookup.Provider registries) throws CommandSyntaxException {
        ItemStack stack = convert(name, Math.max(data, 0), nbt, registries);
        if (stack == null) throw new IllegalArgumentException("there is no such item");
        Set<Item> items = new HashSet<>(Set.of(stack.getItem()));
        if (data < 0) {
            for (int value = 1; value <= LAST_DATA_VALUE; value++) {
                ItemStack other = convert(name, value, nbt, registries);
                if (other != null) items.add(other.getItem());
            }
        }
        return new RuleItem(stack, Set.copyOf(items), amount, data < 0);
    }

    /** What the game makes of an item from a world of 1.12.2, or null when there is none. */
    private static @Nullable ItemStack convert(String name, int data, String nbt, HolderLookup.Provider registries) throws CommandSyntaxException {
        CompoundTag old = new CompoundTag();
        old.putString("id", name.contains(":") ? name : "minecraft:" + name);
        old.putByte("Count", (byte) 1);
        old.putShort("Damage", (short) data);
        if (!nbt.isEmpty()) old.put("tag", TagParser.parseCompoundFully(nbt));
        Dynamic<Tag> now = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, old),
                VERSION_1_12_2, SharedConstants.getCurrentVersion().dataVersion().version());
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), now.getValue()).result()
                .filter(stack -> !stack.isEmpty()).orElse(null);
    }

    /** Puts the item into the inventory, or on the ground for this player alone when it is full. */
    void giveTo(ServerPlayer player) {
        int left = Math.min(amount, MAX_STACKS * stack.getMaxStackSize());
        while (left > 0) {
            ItemStack part = stack.copyWithCount(Math.min(left, stack.getMaxStackSize()));
            left -= part.getCount();
            if (player.getInventory().add(part) && part.isEmpty()) continue;
            ItemEntity dropped = player.createItemStackToDrop(part, false, false);
            if (dropped != null) {
                dropped.setNoPickUpDelay();
                dropped.setTarget(player.getUUID());
                player.level().addFreshEntity(dropped);
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1.4F);
    }

    /** Takes the item from the inventory and then from the ender chest. Returns whether there was one. */
    boolean takeFrom(ServerPlayer player) {
        if (amount == 0) return false;
        int wanted = Math.max(amount, -1);
        int taken = player.getInventory().clearOrCountMatchingItems(this::matches, false, wanted, player.inventoryMenu.getCraftSlots());
        if (wanted < 0 || taken < wanted) {
            taken += ContainerHelper.clearOrCountMatchingItems(player.getEnderChestInventory(), this::matches, wanted < 0 ? wanted : wanted - taken, false);
        }
        return taken > 0;
    }

    boolean matches(ItemStack other) {
        if (!items.contains(other.getItem()) || !isOfAnyDamage && other.getDamageValue() != stack.getDamageValue()) return false;
        DataComponentPatch.SplitResult wanted = stack.getComponentsPatch().split();
        return wanted.removed().stream().noneMatch(other::has) && wanted.added().stream().allMatch(component ->
                component.type() == DataComponents.DAMAGE || includes(other.get(component.type()), component.value()));
    }

    /** An item may have more enchantments than the setting names, as in 1.12.2. */
    private static boolean includes(@Nullable Object has, Object wanted) {
        if (has instanceof ItemEnchantments enchantments && wanted instanceof ItemEnchantments wantedOnes) {
            return wantedOnes.entrySet().stream().allMatch(entry -> enchantments.getLevel(entry.getKey()) == entry.getIntValue());
        }
        return wanted.equals(has);
    }
}
