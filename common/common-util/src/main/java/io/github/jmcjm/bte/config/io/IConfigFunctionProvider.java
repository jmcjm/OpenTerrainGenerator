package io.github.jmcjm.bte.config.io;

import java.util.List;
import io.github.jmcjm.bte.config.ConfigFunction;

public interface IConfigFunctionProvider
{
	<T> ConfigFunction<T> getConfigFunction(String name, T holder, List<String> args);
}
