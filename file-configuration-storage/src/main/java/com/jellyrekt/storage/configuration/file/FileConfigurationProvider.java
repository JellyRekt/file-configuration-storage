package com.jellyrekt.storage.configuration.file;

import java.io.IOException;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;

public interface FileConfigurationProvider {

    FileConfiguration getFileConfiguration();

    void reload() throws IOException, InvalidConfigurationException;

    void save() throws IOException;
}
