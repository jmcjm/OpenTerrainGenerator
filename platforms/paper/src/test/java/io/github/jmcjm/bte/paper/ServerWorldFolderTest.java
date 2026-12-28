package io.github.jmcjm.bte.paper;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ServerWorldFolderTest {

    // The first column are the arguments of the process, separated by commas; without them only the second one is known.
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-cp,x,-jar,paper.jar,--nogui                         | paper.jar --nogui                      | ./from properties",
            "-jar,paper.jar,--world-dir,my worlds,-w,old          | paper.jar --world-dir my worlds -w old | my worlds/old",
            "-jar,paper.jar,--universe=worlds,--level-name=old    | paper.jar --universe=worlds --level-name=old | worlds/old",
            "-jar,paper.jar,-p,25566,-Wworlds,--world,old,nogui   | paper.jar -p 25566 -Wworlds --world old nogui | worlds/old",
            "                                                     | paper.jar --world-container worlds nogui | worlds/from properties",
            "                                                     |                                        | ./from properties",
    })
    void isTheOneTheServerOpens(String process, String javaCommand, String expected, @TempDir Path folder) throws Exception {
        Path properties = Files.writeString(folder.resolve("server.properties"), "level-name=from properties\n");
        List<String> arguments = new ArrayList<>(ServerWorldFolder.programArguments(
                process == null ? List.of() : List.of(process.split(",")), javaCommand == null ? "" : javaCommand));
        arguments.addAll(List.of("--config", properties.toString()));

        assertEquals(Path.of(expected), ServerWorldFolder.of(arguments, ".").path());
    }
}
