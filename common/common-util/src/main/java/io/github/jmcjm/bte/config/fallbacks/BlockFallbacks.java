package io.github.jmcjm.bte.config.fallbacks;

import io.github.jmcjm.bte.config.io.ConfigReadLocation;
import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.RawSettingValue;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.helpers.StringHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Fallbacks.ini of a preset: which block to use for one that does not exist here, such as a block of a mod that is
 * not installed. Block ids are read in many places without knowing their preset, so the rules are entered on the thread
 * that reads a preset or one of its objects, and {@link io.github.jmcjm.bte.util.BTEMaterialReader} applies them.
 */
public final class BlockFallbacks
{
	/** The rules of a preset without the file. */
	public static final BlockFallbacks NONE = new BlockFallbacks("", Map.of());

	private static final Pattern RULE = Pattern.compile("BlockFallback\\s*\\((.*)\\)", Pattern.CASE_INSENSITIVE);
	private static final ThreadLocal<BlockFallbacks> CURRENT = new ThreadLocal<>();

	private record Replacement(String block, int line) { }

	/** A block with the states written in brackets. Data of 1.12 ({@code mod:ore:3}) is a part of the name. */
	private record Source(String name, Set<String> states)
	{
		// Block ids are read in any case, so rules are too.
		static Source of(String text)
		{
			String block = text.replace(" ", "").toLowerCase(Locale.ROOT);
			int bracket = block.indexOf('[');
			if (bracket < 0 || !block.endsWith("]"))
			{
				return new Source(block, Set.of());
			}
			Set<String> states = new HashSet<>(Arrays.asList(block.substring(bracket + 1, block.length() - 1).split(",")));
			states.remove("");
			return new Source(block.substring(0, bracket), states);
		}
	}

	private record Rule(Set<String> states, List<Replacement> replacements) { }

	private final String file;
	private final Map<String, List<Rule>> rules;
	private final Map<String, Optional<LocalMaterialData>> replaced = new ConcurrentHashMap<>();

	private BlockFallbacks(String file, Map<String, List<Rule>> rules)
	{
		this.file = file;
		this.rules = rules;
	}

	/** Until it is closed, block ids read on this thread follow the entered rules. */
	public interface Scope extends AutoCloseable
	{
		@Override
		void close();
	}

	public static BlockFallbacks load(Path presetDir)
	{
		File file = presetDir.resolve(Constants.FALLBACKS_FILE).toFile();
		if (!file.isFile())
		{
			return NONE;
		}
		Map<String, List<Rule>> rules = new HashMap<>();
		for (RawSettingValue line : FileSettingsReader.read(presetDir.getFileName().toString(), file).getRawSettings())
		{
			String text = line.getRawValue().trim();
			Matcher rule = RULE.matcher(text);
			String[] blocks = rule.matches() ? StringHelper.readCommaSeperatedString(rule.group(1)) : new String[0];
			if (blocks.length < 2 || blocks[0].isEmpty())
			{
				BTELog.error("Invalid line {} in {}, it is ignored: {}. Write BlockFallback(Block,Replacement[,Replacement...])",
					line.getLineNumber(), file, text);
				continue;
			}
			List<Replacement> replacements = new ArrayList<>();
			for (int i = 1; i < blocks.length; i++)
			{
				replacements.add(new Replacement(blocks[i], line.getLineNumber()));
			}
			Source source = Source.of(blocks[0]);
			rules.computeIfAbsent(source.name(), k -> new ArrayList<>()).add(new Rule(source.states(), replacements));
		}
		return rules.isEmpty() ? NONE : new BlockFallbacks(file.getPath(), rules);
	}

	/** The rules entered on this thread. */
	public static BlockFallbacks current()
	{
		BlockFallbacks current = CURRENT.get();
		return current == null ? NONE : current;
	}

	public Scope enter()
	{
		BlockFallbacks previous = CURRENT.get();
		CURRENT.set(this);
		return () -> {
			if (previous == null)
			{
				CURRENT.remove();
			} else {
				CURRENT.set(previous);
			}
		};
	}

	/**
	 * The block to use for {@code block}, which prints as {@code block} so that files keep their text. Null if the block
	 * exists itself, no rule names it or none of its replacements exists.
	 */
	public LocalMaterialData replace(String block, IMaterialReader reader)
	{
		if (this.rules.isEmpty() || block == null)
		{
			return null;
		}
		Optional<LocalMaterialData> known = this.replaced.get(block);
		if (known == null)
		{
			known = Optional.ofNullable(find(block.trim(), replacementsOf(block), reader));
			this.replaced.put(block, known);
		}
		return known.orElse(null);
	}

	private LocalMaterialData find(String block, List<Replacement> replacements, IMaterialReader reader)
	{
		if (replacements.isEmpty() || reader.readDerivedMaterial(block) != null)
		{
			return null;
		}
		for (Replacement replacement : replacements)
		{
			LocalMaterialData material = reader.readDerivedMaterial(replacement.block());
			if (material != null)
			{
				ConfigReadLocation.reportReplacedMaterial(this.file, block, replacement.block());
				return material.asReplacementOf(block, replacement.block());
			}
		}
		// Nothing replaces the block, so its own error follows. These say why the rule did not help.
		for (Replacement replacement : replacements)
		{
			Object previousLocation = ConfigReadLocation.enter(this.file, replacement.line());
			try
			{
				reader.readMaterial(replacement.block());
			}
			catch (InvalidConfigException ignored) { /* Reported by the reader */ }
			finally
			{
				ConfigReadLocation.restore(previousLocation);
			}
		}
		return null;
	}

	// BTE writes every state of a block that exists, or none for the default state, so a preset saved with the mod
	// can name more states than its author and the rule. The rule with the most states goes first.
	private List<Replacement> replacementsOf(String block)
	{
		Source source = Source.of(block);
		return this.rules.getOrDefault(source.name(), List.of()).stream()
			.filter(rule -> source.states().containsAll(rule.states()))
			.sorted(Comparator.comparingInt((Rule rule) -> rule.states().size()).reversed())
			.flatMap(rule -> rule.replacements().stream())
			.toList();
	}
}
