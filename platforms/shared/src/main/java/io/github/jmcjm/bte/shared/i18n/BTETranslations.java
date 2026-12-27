package io.github.jmcjm.bte.shared.i18n;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime translation map for dynamically registered BTE translation keys.
 * Populated during world preset registration, consumed by {@code LanguageMixin}.
 */
public final class BTETranslations {

    private static final ConcurrentHashMap<String, String> translations = new ConcurrentHashMap<>();

    private BTETranslations() {}

    public static void put(String key, String value) {
        translations.put(key, value);
    }

    public static String get(String key) {
        return translations.get(key);
    }

    public static boolean has(String key) {
        return translations.containsKey(key);
    }
}
