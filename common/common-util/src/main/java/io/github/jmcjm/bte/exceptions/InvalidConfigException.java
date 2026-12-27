package io.github.jmcjm.bte.exceptions;

@SuppressWarnings("serial")
public class InvalidConfigException extends Exception
{
	public InvalidConfigException(String string)
	{
		super(string);
	}

	/**
	 * For errors in a preset's text, which can repeat for thousands of lines: no stack trace and no suppressed
	 * exceptions, so one instance can be thrown again and creating it costs little.
	 */
	protected InvalidConfigException(String string, boolean withStackTrace)
	{
		super(string, null, withStackTrace, withStackTrace);
	}

}
