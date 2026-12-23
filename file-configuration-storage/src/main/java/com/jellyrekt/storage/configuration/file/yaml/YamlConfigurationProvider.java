package com.jellyrekt.storage.configuration.file.yaml;

import java.io.File;
import java.io.IOException;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import com.jellyrekt.storage.configuration.file.FileConfigurationProvider;

public class YamlConfigurationProvider implements FileConfigurationProvider {
    private final File file;
    private FileConfiguration config;

    public YamlConfigurationProvider(File parent, String fileName) throws IOException {
        file = new File(parent, fileName);
        reload();
    }

    @Override
    public FileConfiguration getFileConfiguration() {
        return config;
    }

    /**
     * Reads the file again, creating it if it doesn't exist.
     *
     * @throws IOException if the file can't be read or isn't valid YAML; the last configuration read is kept
     */
    @Override
    public void reload() throws IOException {
        createFileIfNotExists();
        config = read();
    }

    // YamlConfiguration.loadConfiguration logs invalid YAML and returns an empty configuration, which a
    // later save would write over the file.
    private FileConfiguration read() throws IOException {
        var configuration = new YamlConfiguration();
        try {
            configuration.load(file);
        } catch (InvalidConfigurationException ex) {
            throw new IOException(String.format("%s is not valid YAML", file), ex);
        }
        return configuration;
    }

    private void createFileIfNotExists() throws IOException {
        if (!file.exists()) {
            file.createNewFile();
        }
    }

    @Override
    public void save() throws IOException {
        createFileIfNotExists();
        config.save(file);
    }
}
