package io.github.jmcjm.bte.util.materials;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import io.github.jmcjm.bte.config.yaml.MaterialSetDeserializer;
import io.github.jmcjm.bte.config.yaml.MaterialSetSerializer;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.exceptions.UnresolvedMaterialException;
import io.github.jmcjm.bte.util.BTEMaterialReader;


/**
 * A material set that accepts special values such as "All" or "Solid". These
 * special values make it almost impossible to know which materials are in
 * this set, and as such, this set can't be iterated over and its size remains
 * unknown.
 */
@JsonDeserialize(using = MaterialSetDeserializer.class)
@JsonSerialize(using = MaterialSetSerializer.class)
public class MaterialSet
{
	// A 1.12 id with block data ("LOG:4", "17:1"): in 1.12 it matched that data value only.
	private static final Pattern LEGACY_DATA = Pattern.compile(".*:\\d+");

	private final List<Entry> entries = new ArrayList<>();
	// Sorted hashes of the registry names of entries matching every state.
	private int[] anyStateNames = new int[0];
	// Sorted hashes of the block states of exact entries.
	private int[] exactStates = new int[0];
	private Entry[] propertyEntries = new Entry[0];
	private Set<LocalMaterialTag> tags = new LinkedHashSet<>();
	// What the set is written back as: each item as it was written, in its place in the list. Ids that do not
	// resolve are kept here only.
	private List<String> written = new ArrayList<>();
	private MaterialGroup group = MaterialGroup.NONE;

	/**
	 * One block of the set, with the text it was written as (null when made in code). {@code properties} null:
	 * every state of the block; empty: exactly the state of {@code material}; otherwise the states with these
	 * property values, taken from the text because the reader may change them (leaves get distance 1).
	 */
	private record Entry(LocalMaterialData material, Map<String, String> properties, String text)
	{
		boolean matchesProperties(LocalMaterialData other)
		{
			if (!this.material.getRegistryName().equals(other.getRegistryName()))
			{
				return false;
			}
			for (Map.Entry<String, String> property : this.properties.entrySet())
			{
				if (!property.getValue().equals(other.getPropertyValue(property.getKey())))
				{
					return false;
				}
			}
			return true;
		}

		Entry rotate()
		{
			LocalMaterialData rotated = this.material.rotate();
			if (this.properties == null || this.properties.isEmpty())
			{
				return new Entry(rotated, this.properties, this.text);
			}
			Map<String, String> rotatedProperties = new LinkedHashMap<>();
			for (Map.Entry<String, String> property : this.properties.entrySet())
			{
				// Side names (a fence's north=true) turn with the block, and so do side values (facing=north),
				// which the rotated state carries. A value the reader replaced is not directional and stays.
				String name = rotateSideName(property.getKey());
				String value = property.getValue();
				String rotatedValue = rotated.getPropertyValue(name);
				rotatedProperties.put(name, value.equals(this.material.getPropertyValue(property.getKey())) && rotatedValue != null ? rotatedValue : value);
			}
			return new Entry(rotated, rotatedProperties, this.text);
		}
	}

	// The same turn as LocalMaterialData.rotate(): counterclockwise, north to west.
	private static String rotateSideName(String name)
	{
		return switch (name)
		{
			case "north" -> "west";
			case "west" -> "south";
			case "south" -> "east";
			case "east" -> "north";
			default -> name;
		};
	}

	public static MaterialSet of(LocalMaterialBase ...materials) {
		MaterialSet set = new MaterialSet();
		for (LocalMaterialBase base : materials) {
			if (base instanceof LocalMaterialData data) {
				set.addEntry(new Entry(data, null, null));
			} else if (base instanceof LocalMaterialTag tag) {
				set.addTag(tag);
			}
		}

		return set;
	}

	/**
	 * Adds the given material to the list.
	 *
	 * <p>If the material is "All", all materials in existence are added to the list. If the material is
	 * "Solid", all solid materials are added to the list. Otherwise the material reader reads it.
	 *
	 * <p>A block id without properties matches every state of that block, as a 1.12 name without data matched
	 * every data value. An id with properties ({@code minecraft:oak_log[axis=x]}) matches the states that have
	 * those property values, whatever their other properties. A 1.12 id with data ({@code LOG:4}) matches the
	 * one state it is read as.
	 *
	 * @param input The name of the material to add.
	 * @throws InvalidConfigException If the name is invalid.
	 */
	public void parseAndAdd(String input) throws InvalidConfigException
	{
		MaterialGroup group = MaterialGroup.ofKeyword(input);
		if (group != null)
		{
			this.group = group;
			write(input.trim());
			return;
		}

		LocalMaterialBase base;
		try
		{
			base = BTEMaterialReader.get().read(input);
		}
		catch (UnresolvedMaterialException e)
		{
			write(input.trim());
			return;
		}

		if (base instanceof LocalMaterialTag tag) {
			addTag(tag);
		} else if (base instanceof LocalMaterialData data) {
			addEntry(new Entry(data, specifiedProperties(data.getReadText(input.trim())), input.trim()));
		} else {
			throw new InvalidConfigException("Invalid block check, material \"" + input + "\" could not be found.");
		}
	}

	// Block ids and property names are read case-insensitively, as the material reader does.
	private static Map<String, String> specifiedProperties(String input)
	{
		int open = input.indexOf('[');
		if (open >= 0)
		{
			int close = input.lastIndexOf(']');
			Map<String, String> properties = new LinkedHashMap<>();
			for (String pair : input.substring(open + 1, close > open ? close : input.length()).toLowerCase(Locale.ROOT).split(","))
			{
				int eq = pair.indexOf('=');
				if (eq > 0)
				{
					properties.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
				}
			}
			return properties;
		}
		return LEGACY_DATA.matcher(input).matches() ? Map.of() : null;
	}

	private void addEntry(Entry entry)
	{
		for (Entry existing : this.entries)
		{
			boolean same = entry.text() != null
				? entry.text().equals(existing.text())
				: existing.text() == null && existing.material().hashCode() == entry.material().hashCode()
					&& Objects.equals(existing.properties(), entry.properties());
			if (same)
			{
				return;
			}
		}
		this.entries.add(entry);
		rebuildLookup();
		// The material's name drops default values and names a non-default state in full, either of which
		// would change the entry's meaning when the file is read again.
		write(entry.text() != null ? entry.text() : entry.material().toString());
	}

	private void write(String text)
	{
		if (!this.written.contains(text))
		{
			this.written.add(text);
		}
	}

	private void addTag(LocalMaterialTag entry)
	{
		if (this.tags.add(entry) && entry.toString() != null)
		{
			write(entry.toString());
		}
	}

	// Rebuilt whole on every change, before the set is shared between worker threads.
	private void rebuildLookup()
	{
		int[] names = new int[this.entries.size()];
		int[] states = new int[this.entries.size()];
		int nameCount = 0;
		int stateCount = 0;
		List<Entry> withProperties = new ArrayList<>();
		for (Entry entry : this.entries)
		{
			// "blank" (a BO4 placeholder) is no block: kept for write-back, matches nothing.
			if (entry.material().isEmpty() || entry.material().getRegistryName() == null)
			{
				continue;
			}
			if (entry.properties() == null)
			{
				names[nameCount++] = entry.material().getRegistryName().hashCode();
			}
			else if (entry.properties().isEmpty())
			{
				states[stateCount++] = entry.material().hashCode();
			}
			else
			{
				withProperties.add(entry);
			}
		}
		this.anyStateNames = sorted(names, nameCount);
		this.exactStates = sorted(states, stateCount);
		this.propertyEntries = withProperties.toArray(new Entry[0]);
	}

	private static int[] sorted(int[] values, int count)
	{
		int[] sorted = Arrays.copyOf(values, count);
		Arrays.sort(sorted);
		return sorted;
	}

	/**
	 * Gets whether the specified material is in this collection. Returns
	 * false if the material is null.
	 *
	 * @param material The material to check.
	 * @return True if the material is in this set.
	 */
	public boolean contains(LocalMaterialData material)
	{
		if (material == null || material.isEmpty())
		{
			return false;
		}
		if (group.contains(material))
		{
			return true;
		}
		if (Arrays.binarySearch(this.exactStates, material.hashCode()) >= 0)
		{
			return true;
		}
		if (Arrays.binarySearch(this.anyStateNames, material.getRegistryName().hashCode()) >= 0)
		{
			return true;
		}
		for (Entry entry : this.propertyEntries)
		{
			if (entry.matchesProperties(material))
			{
				return true;
			}
		}
		for(LocalMaterialTag entry : this.tags)
		{
			if(material.isBlockTag(entry))
			{
				return true;
			}
		}

		return false;
	}

	/**
	 * Returns the list as it was written, comma separated, without brackets around it. Entries made in code
	 * are written by their material's name.
	 *
	 * @return The string.
	 */
	@Override
	public String toString()
	{
		return String.join(",", this.written);
	}

	/**
	 * Gets a new material set where all blocks are rotated.
	 *
	 * @return The new material set.
	 */
	public MaterialSet rotate()
	{
		MaterialSet rotated = new MaterialSet();
		rotated.group = this.group;
		for (Entry entry : this.entries)
		{
			rotated.entries.add(entry.rotate());
		}
		rotated.rebuildLookup();
		rotated.tags = this.tags;
		rotated.written = this.written;
		return rotated;
	}
}
