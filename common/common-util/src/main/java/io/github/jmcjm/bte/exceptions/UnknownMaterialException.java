package io.github.jmcjm.bte.exceptions;

/**
 * A block id that is not registered, for example a block of a mod that is not installed, or a registered block
 * written with properties it does not have.
 */
@SuppressWarnings("serial")
public class UnknownMaterialException extends UnresolvedMaterialException
{
	private final boolean invalidProperties;

	public UnknownMaterialException(String id)
	{
		this(id, false);
	}

	private UnknownMaterialException(String id, boolean invalidProperties)
	{
		super(id, (invalidProperties ? "Invalid block state " : "Unknown block id ") + id);
		this.invalidProperties = invalidProperties;
	}

	/**
	 * The block exists, but not with the properties written in brackets.
	 */
	public static UnknownMaterialException invalidProperties(String id)
	{
		return new UnknownMaterialException(id, true);
	}

	@Override
	public String getKind()
	{
		return this.invalidProperties ? "Invalid block state" : "Unknown block id";
	}

	@Override
	public String getAdvice()
	{
		return this.invalidProperties
			? "The block exists but has no such properties; correct them."
			: "Install the mod that adds it or correct the id.";
	}
}
