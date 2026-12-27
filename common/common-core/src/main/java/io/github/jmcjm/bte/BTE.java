package io.github.jmcjm.bte;

/**
 * Main entry-point. Used to access BTEEngine.
 * BTEEngine is implemented and provided by the platform-specific
 * layer and holds any objects and methods used during a session.
 */
public class BTE
{
	private static BTEEngine Engine;

	private BTE() { }

	// Engine

	public static void startEngine(BTEEngine engine)
	{
		if (Engine != null)
		{
			throw new IllegalStateException("Engine is already set.");
		}

		Engine = engine;
		engine.onStart();
	}

	public static BTEEngine getEngine()
	{
		if (Engine == null)
		{
			throw new IllegalStateException("Engine is not started.");
		}
		return Engine;
	}

}
