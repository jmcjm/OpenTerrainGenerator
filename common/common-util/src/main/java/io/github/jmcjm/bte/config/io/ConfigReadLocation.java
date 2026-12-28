package io.github.jmcjm.bte.config.io;

import io.github.jmcjm.bte.exceptions.UnresolvedMaterialException;
import io.github.jmcjm.bte.util.BTELog;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The config file and line being parsed on this thread, so that errors raised deep inside material parsing
 * can name where they come from, and whether a setting skipped a block id that did not resolve.
 */
public final class ConfigReadLocation
{
	private record Location(String file, int line) { }
	private record Report(String file, String id) { }

	private static final ThreadLocal<Location> CURRENT = new ThreadLocal<>();
	private static final ThreadLocal<Boolean> UNRESOLVED_IN_SETTING = new ThreadLocal<>();
	private static final Set<Report> REPORTED = ConcurrentHashMap.newKeySet();
	private static final Set<Report> REPORTED_REPLACEMENTS = ConcurrentHashMap.newKeySet();

	private ConfigReadLocation() { }

	/**
	 * Sets the location for this thread and returns the previous one, to be passed to {@link #restore(Object)}.
	 */
	public static Object enter(String file, int line)
	{
		Location previous = CURRENT.get();
		CURRENT.set(new Location(file, line));
		return previous;
	}

	public static void restore(Object previous)
	{
		if (previous == null)
		{
			CURRENT.remove();
		} else {
			CURRENT.set((Location) previous);
		}
	}

	/**
	 * Logs an unresolved block id once per file and id. The error is in the main log category, which is
	 * always on, because the preset needs attention and nothing else will tell its author.
	 */
	public static void reportUnresolvedMaterial(UnresolvedMaterialException e)
	{
		Location location = CURRENT.get();
		String file = location == null ? "unknown file" : location.file();
		if (!REPORTED.add(new Report(file, e.getLowerCaseId())))
		{
			return;
		}
		if (location != null && location.line() > 0)
		{
			BTELog.error("{} {} in {} on line {}, the line or list entry is skipped and kept as written. {}",
				e.getKind(), e.getId(), file, location.line(), e.getAdvice());
		} else {
			BTELog.error("{} {} in {}, the line or list entry is skipped and kept as written. {}",
				e.getKind(), e.getId(), file, e.getAdvice());
		}
	}

	/** Logs once per Fallbacks.ini and block id that the file replaces the block. */
	public static void reportReplacedMaterial(String fallbacksFile, String id, String replacement)
	{
		if (REPORTED_REPLACEMENTS.add(new Report(fallbacksFile, id.toLowerCase(Locale.ROOT))))
		{
			BTELog.info("Block {} does not exist here, {} is used instead, as {} says.", id, replacement, fallbacksFile);
		}
	}

	/**
	 * Starts a new round of reports, so that reloading presets reports their unresolved ids again.
	 */
	public static void resetReports()
	{
		REPORTED.clear();
		REPORTED_REPLACEMENTS.clear();
	}

	/**
	 * Called by a setting type that skipped an unresolved entry but still returned a value.
	 */
	public static void markSettingUnresolved()
	{
		UNRESOLVED_IN_SETTING.set(Boolean.TRUE);
	}

	static void beginSetting()
	{
		UNRESOLVED_IN_SETTING.remove();
	}

	static boolean endSetting()
	{
		boolean unresolved = UNRESOLVED_IN_SETTING.get() != null;
		UNRESOLVED_IN_SETTING.remove();
		return unresolved;
	}

	static boolean isUnresolved(Throwable e)
	{
		for (Throwable t = e; t != null; t = t.getCause())
		{
			if (t instanceof UnresolvedMaterialException)
			{
				return true;
			}
		}
		return false;
	}
}
