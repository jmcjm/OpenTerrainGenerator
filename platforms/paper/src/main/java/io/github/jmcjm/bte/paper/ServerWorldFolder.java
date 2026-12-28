package io.github.jmcjm.bte.paper;

import io.papermc.paper.configuration.PaperConfigurationsInitializer;
import joptsimple.OptionParser;
import joptsimple.OptionSet;
import net.minecraft.server.dedicated.Settings;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/**
 * The folder of the world that the server is going to open. A plugin is asked for its bootstrap before the server has read
 * its settings, so this reads the command line and server.properties the way {@code net.minecraft.server.Main} does later.
 */
record ServerWorldFolder(Path path, String levelName) {

    static ServerWorldFolder ofThisServer() {
        String[] processArguments = ProcessHandle.current().info().arguments().orElse(new String[0]);
        return of(programArguments(List.of(processArguments), System.getProperty("sun.java.command", "")),
                PaperConfigurationsInitializer.earlyGlobalConfig().misc.worldContainer);
    }

    static ServerWorldFolder of(List<String> arguments, String configuredContainer) {
        OptionParser parser = new OptionParser();
        parser.allowsUnrecognizedOptions();
        var config = parser.acceptsAll(List.of("c", "config")).withRequiredArg().defaultsTo("server.properties");
        var container = parser.acceptsAll(List.of("W", "world-dir", "universe", "world-container")).withRequiredArg().defaultsTo(configuredContainer);
        var world = parser.acceptsAll(List.of("w", "world", "level-name")).withRequiredArg();
        OptionSet options = parser.parse(arguments.toArray(String[]::new));
        String levelName = options.has(world) ? options.valueOf(world) : levelName(new File(options.valueOf(config)).toPath());
        return new ServerWorldFolder(new File(options.valueOf(container)).toPath().resolve(levelName), levelName);
    }

    /**
     * The arguments after the main class or jar. The Java launcher gives them with that name in front, joined by spaces, and
     * the arguments of the process, which not every system tells, say where one with a space ends.
     */
    static List<String> programArguments(List<String> processArguments, String javaCommand) {
        for (int i = 0; i < processArguments.size(); i++) {
            if (String.join(" ", processArguments.subList(i, processArguments.size())).equals(javaCommand)) {
                return processArguments.subList(i + 1, processArguments.size());
            }
        }
        return Arrays.stream(javaCommand.split(" ")).skip(1).toList();
    }

    private static String levelName(Path serverProperties) {
        Properties properties = Files.isRegularFile(serverProperties) ? Settings.loadFromFile(serverProperties) : new Properties();
        return properties.getProperty("level-name", "world");
    }
}
