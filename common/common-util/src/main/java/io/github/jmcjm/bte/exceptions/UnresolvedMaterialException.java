package io.github.jmcjm.bte.exceptions;

import java.util.Locale;

/**
 * A block id BTE cannot resolve to one block. The config line or list entry that uses it is skipped and
 * kept as written, so that the preset works again unchanged once the id resolves (a mod is installed
 * again) or once its author fixes it.
 */
@SuppressWarnings("serial")
public abstract class UnresolvedMaterialException extends InvalidConfigException
{
	private final String id;
	private final String lowerCaseId;

	protected UnresolvedMaterialException(String id, String message)
	{
		super(message, false);
		this.id = id;
		this.lowerCaseId = id.toLowerCase(Locale.ROOT);
	}

	public String getId()
	{
		return this.id;
	}

	public String getLowerCaseId()
	{
		return this.lowerCaseId;
	}

	/**
	 * What is wrong with the id, for the log line, such as "Unknown block id".
	 */
	public abstract String getKind();

	/**
	 * What the preset author should do, for the log line.
	 */
	public abstract String getAdvice();
}
