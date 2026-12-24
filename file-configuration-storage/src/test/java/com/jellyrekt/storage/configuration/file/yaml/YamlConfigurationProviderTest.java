package com.jellyrekt.storage.configuration.file.yaml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YamlConfigurationProviderTest {

    private static final String INVALID_YAML = "key:\n\tnested: value\n";

    @TempDir
    private Path folder;

    private Path file;

    @BeforeEach
    void setUp() {
        file = folder.resolve("config.yml");
    }

    @Test
    void constructor_throwsAndLeavesTheFileUntouched_whenTheFileIsNotValidYaml() throws Exception {
        Files.writeString(file, INVALID_YAML);

        assertThrows(InvalidConfigurationException.class, this::createProvider);

        assertEquals(INVALID_YAML, Files.readString(file));
    }

    @Test
    void reload_throwsAndKeepsTheLastConfiguration_whenTheFileIsNotValidYaml() throws Exception {
        Files.writeString(file, "key: value\n");
        var provider = createProvider();
        Files.writeString(file, INVALID_YAML);

        assertThrows(InvalidConfigurationException.class, provider::reload);

        assertEquals("value", provider.getFileConfiguration().getString("key"));
        assertEquals(INVALID_YAML, Files.readString(file));
    }

    @Test
    void reload_readsTheCurrentFile() throws Exception {
        Files.writeString(file, "key: value\n");
        var provider = createProvider();
        Files.writeString(file, "key: changed\n");

        provider.reload();

        assertEquals("changed", provider.getFileConfiguration().getString("key"));
    }

    private YamlConfigurationProvider createProvider() throws Exception {
        return new YamlConfigurationProvider(folder.toFile(), "config.yml");
    }
}
