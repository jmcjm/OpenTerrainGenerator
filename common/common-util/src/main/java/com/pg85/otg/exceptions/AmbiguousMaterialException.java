package com.pg85.otg.exceptions;

/**
 * A block id that names different blocks in different Minecraft versions, so OTG cannot tell which one
 * the preset means.
 */
@SuppressWarnings("serial")
public class AmbiguousMaterialException extends UnresolvedMaterialException
{
	private final String hint;

	public AmbiguousMaterialException(String id, String hint)
	{
		super(id, "Ambiguous block id " + id + ": " + hint);
		this.hint = hint;
	}

	public String getHint()
	{
		return this.hint;
	}

	@Override
	public String getKind()
	{
		return "Ambiguous block id";
	}

	@Override
	public String getAdvice()
	{
		return "Use " + this.hint;
	}
}
