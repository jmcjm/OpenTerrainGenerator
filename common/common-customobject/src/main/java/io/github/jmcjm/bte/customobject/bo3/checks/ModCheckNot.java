package io.github.jmcjm.bte.customobject.bo3.checks;

import io.github.jmcjm.bte.interfaces.IModLoadedChecker;

public class ModCheckNot extends ModCheck
{
	@Override
	public String makeString()
	{
		return makeString("ModCheckNot");
	}
	
	public boolean evaluate(IModLoadedChecker modLoadedChecker)
	{
		return !super.evaluate(modLoadedChecker);
	}
}
