package io.github.jmcjm.bte.customobject.bofunctions;

import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.nbt.NamedBinaryTag;

import java.util.regex.Pattern;

/**
 * Up to 1.12 the NBT file of an object said which skull, banner, bed or potted plant a block was. Each of them is a
 * block of its own now.
 */
public final class LegacyBlockEntities
{
	private static final String[] SKULLS = {
		"skeleton_skull", "wither_skeleton_skull", "zombie_head", "player_head", "creeper_head", "dragon_head"
	};
	private static final String[] COLORS = {
		"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
		"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
	};

	// 1.12 names, which say no colour. A name of today does, and the game's data fixers renumber the tag in converted files.
	private static final Pattern BANNER_112 = Pattern.compile("(minecraft:)?(176|177|standing_banner|wall_banner)([:.][0-9]+)?", Pattern.CASE_INSENSITIVE);
	private static final Pattern BED_112 = Pattern.compile("(minecraft:)?(26|bed|bed_block)([:.][0-9]+)?", Pattern.CASE_INSENSITIVE);

	private LegacyBlockEntities() { }

	/**
	 * @param text    The block as the line writes it.
	 * @param written The block read from that text. It keeps its place on the wall or floor and its direction.
	 * @return The block with the content of the NBT file, or {@code written} if the file has no such content or BTE
	 * has no block for it.
	 */
	public static LocalMaterialData withContent(String text, LocalMaterialData written, NamedBinaryTag nbt, IMaterialReader materialReader)
	{
		if (written.isReplacement())
		{
			return written;
		}
		String name = written.getRegistryName();
		String id = null;
		if (nbt.getTag("SkullType") != null)
		{
			int type = number(nbt, "SkullType");
			String skull = SKULLS[type > 0 && type < SKULLS.length ? type : 0];
			if (name != null && (name.endsWith("_wall_skull") || name.endsWith("_wall_head")))
			{
				int kind = skull.lastIndexOf('_');
				id = skull.substring(0, kind) + "_wall" + skull.substring(kind) + "[facing=" + written.getPropertyValue("facing") + "]";
			}
			else
			{
				String rotation = nbt.getTag("Rot") != null ? Integer.toString(number(nbt, "Rot") & 15) : written.getPropertyValue("rotation");
				id = skull + (rotation != null ? "[rotation=" + rotation + "]" : "");
			}
		}
		else if (nbt.getTag("Base") != null && BANNER_112.matcher(text.trim()).matches())
		{
			String facing = written.getPropertyValue("facing");
			id = COLORS[15 - (number(nbt, "Base") & 15)]
				+ (facing != null ? "_wall_banner[facing=" + facing : "_banner[rotation=" + written.getPropertyValue("rotation")) + "]";
		}
		else if (nbt.getTag("color") != null && BED_112.matcher(text.trim()).matches())
		{
			id = COLORS[number(nbt, "color") & 15] + "_bed[facing=" + written.getPropertyValue("facing") + ",part=" + written.getPropertyValue("part") + "]";
		}
		else if (nbt.getTag("Item") != null)
		{
			NamedBinaryTag item = nbt.getTag("Item");
			if (item.getType() == NamedBinaryTag.Type.TAG_String)
			{
				id = "potted_" + withoutNamespace((String) item.getValue());
			}
			else if (item.getType() == NamedBinaryTag.Type.TAG_Int)
			{
				LocalMaterialData content = materialReader.readDerivedMaterial(Integer.toString((int) item.getValue()));
				id = content != null ? "potted_" + withoutNamespace(content.getName()) : null;
			}
		}
		LocalMaterialData derived = id != null ? materialReader.readDerivedMaterial("minecraft:" + id) : null;
		return derived != null ? derived : written;
	}

	private static int number(NamedBinaryTag nbt, String tag)
	{
		return ((Number) nbt.getTag(tag).getValue()).intValue();
	}

	private static String withoutNamespace(String id)
	{
		return id.substring(id.indexOf(':') + 1);
	}
}
