package io.github.jmcjm.bte.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** The version as people see it, such as {@code alpha-1.0}. The loaders know it as {@code 1.0-alpha}. */
public final class BTEVersion {

    public static final String NAME = read();

    private BTEVersion() {}

    private static String read() {
        try (InputStream in = BTEVersion.class.getResourceAsStream("/bte-version.txt")) {
            return in == null ? "unknown" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
