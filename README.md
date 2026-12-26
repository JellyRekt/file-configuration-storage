# FileConfigurationStorage

[![Maven Central](https://img.shields.io/maven-central/v/com.jellyrekt.storage/file-configuration-storage)](https://central.sonatype.com/artifact/com.jellyrekt.storage/file-configuration-storage) 
[![javadoc](https://javadoc.io/badge2/com.jellyrekt.storage/file-configuration-storage/javadoc.svg)](https://javadoc.io/doc/com.jellyrekt.storage/file-configuration-storage)

Provides a standard API and abstraction layer over Bukkit's `FileConfiguration`.

## Installation

Add the following dependency to the `dependencies` section in your POM:

```xml
<dependency>
  <groupId>com.jellyrekt.storage</groupId>
  <artifactId>file-configuration-storage</artifactId>
  <version>1.2.0</version>
</dependency>
```

### Shading

If you are using this in a Bukkit plugin, shade the library into your plugin JAR so it is available on the server's classpath at runtime:

```xml
<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-shade-plugin</artifactId>
            <version>3.5.3</version>
            <executions>
                <execution>
                    <phase>package</phase>
                    <goals>
                        <goal>shade</goal>
                    </goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

## Usage

### Single config file backed by a plugin's data folder

Extend `FileConfigurationStorage` and inject a `FileConfigurationProvider` to read and write your plugin's `config.yml`.

```java
public class MyPluginConfig extends FileConfigurationStorage {

    public MyPluginConfig(FileConfigurationProvider provider) {
        super(provider);
    }

    public String getWelcomeMessage() {
        return getFileConfiguration().getString("welcome-message", "Hello!");
    }
}
```

Wire it up in your plugin's `onEnable()` using `JavaPluginConfigurationProvider`, which automatically targets `config.yml` in the plugin's data folder:

```java
@Override
public void onEnable() {
    try {
        MyPluginConfig config = new MyPluginConfig(new JavaPluginConfigurationProvider(this));
        getLogger().info(config.getWelcomeMessage());
    } catch (IOException | InvalidConfigurationException ex) {
        getLogger().log(Level.SEVERE, "config.yml could not be loaded", ex);
        getServer().getPluginManager().disablePlugin(this);
    }
}
```

To reload from disk or flush changes back (a failed reload throws, and keeps the last configuration read):

```java
FileConfigurationProvider provider = new JavaPluginConfigurationProvider(this);
provider.reload(); // re-reads from disk
provider.save();   // writes in-memory changes back to disk
```

---

### Multiple YAML files in a directory

Use `MultiYamlConfigurationStorage` when each logical entity has its own YAML file (e.g. one file per player, world, or arena).

```java
public class PlayerDataStorage extends MultiYamlConfigurationStorage {

    public PlayerDataStorage(YamlConfigurationProviderManager manager) {
        super(manager);
    }

    public void loadPlayer(UUID playerId) throws IOException, InvalidConfigurationException {
        registerConfiguration(playerId.toString()); // loads <dataFolder>/players/<uuid>.yml
    }

    public int getBalance(UUID playerId) {
        return getConfiguration(playerId.toString())
            .map(config -> config.getInt("balance", 0))
            .orElse(0);
    }

    public void savePlayer(UUID playerId) throws IOException {
        save(playerId.toString());
    }
}
```

Create the storage with a `YamlConfigurationProviderManager` pointed at your directory:

```java
File playersDir = new File(getDataFolder(), "players");
YamlConfigurationProviderManager manager = new YamlConfigurationProviderManager(playersDir);
PlayerDataStorage storage = new PlayerDataStorage(manager);
```

---

### Decoupling domain code from Bukkit via `FileConfigurationProvider`

Inject `FileConfigurationProvider` into domain classes to keep Bukkit's `FileConfiguration` out of your core logic and improve testability:

```java
public class EconomyConfig {
    private final FileConfigurationProvider provider;

    public EconomyConfig(FileConfigurationProvider provider) {
        this.provider = provider;
    }

    public String getDefaultCurrency() {
        return provider.getFileConfiguration().getString("default-currency", "gold");
    }
}
```

In tests, supply a fake provider that returns a pre-populated `YamlConfiguration` without touching the file system. In production, supply a `JavaPluginConfigurationProvider` or a `YamlConfigurationProvider` pointed at the appropriate file.

See [file-configuration-storage-test](file-configuration-storage-test/README.md) for ready-made test utilities including `StringYamlConfigurationProvider`.

## Upgrading

### From 1.x to 2.x

Version 2 no longer hides a broken YAML file. In 1.x, a file with a syntax error was read as an empty configuration, and the next `save()` replaced the user's file with it. In 2.x, reading that file throws Bukkit's `org.bukkit.configuration.InvalidConfigurationException`.

It also removes the package `com.jellyrekt.storage.fileconfiguration`, deprecated since 1.2.0.

**1. Change the version** of `com.jellyrekt.storage:file-configuration-storage` to 2.x. If you use `file-configuration-storage-test`, it needs to be 1.0.1 or later.

**2. Replace the removed package.** If your code imports from `com.jellyrekt.storage.fileconfiguration`, replace that prefix with `com.jellyrekt.storage.configuration.file` everywhere. The class names and the `yaml` and `javaplugin` subpackages are the same:

```java
// 1.x
import com.jellyrekt.storage.fileconfiguration.javaplugin.JavaPluginConfigurationProvider;
// 2.x
import com.jellyrekt.storage.configuration.file.javaplugin.JavaPluginConfigurationProvider;
```

The new `FileConfigurationStorage` has a public `save()` that throws `IOException`. If your subclass declares its own `save()`, make it a public `void` override, or remove it and use the inherited one.

**3. Handle the new exception.** It's a checked exception and not an `IOException`, so code that handles only `IOException` stops compiling. These now declare both:

- `new YamlConfigurationProvider(...)`
- `new JavaPluginConfigurationProvider(...)`
- `FileConfigurationProvider.reload()`
- `FileConfigurationProviderManager.registerFileConfiguration(...)`
- `MultiYamlConfigurationStorage.registerConfiguration(...)`

Don't catch it just to carry on with an empty or default configuration, because saving that would overwrite the user's file. What to do instead depends on when it happens.

When the plugin starts, report the problem and stop:

```java
@Override
public void onEnable() {
    try {
        provider = new JavaPluginConfigurationProvider(this);
    } catch (IOException | InvalidConfigurationException ex) {
        getLogger().log(Level.SEVERE, "config.yml could not be loaded", ex);
        getServer().getPluginManager().disablePlugin(this);
        return;
    }
    // ...
}
```

When a running plugin reloads, report the problem and carry on. The provider keeps the last configuration it read:

```java
try {
    provider.reload();
} catch (IOException | InvalidConfigurationException ex) {
    getLogger().log(Level.WARNING, "config.yml could not be reloaded, so the previous settings stay in use", ex);
}
```

Name the file in your message, as above, because the exception's own message may not.

**4. Check code that already catches `Exception`.** It still compiles, but it now also runs for a broken file. Make sure it doesn't continue with an empty configuration.

Your own implementations of `FileConfigurationProvider` need no change, unless they call one of the methods above.

## Releasing

Releases are only made by hand. In GitHub, open Actions → Release → Run workflow, keep the branch on `main`, and choose the module. It releases the version in that module's `pom.xml` without `-SNAPSHOT`: it runs the tests, publishes the signed artifacts to Maven Central, then tags the release as `<module>/v<version>` and creates the GitHub release with generated notes.

Afterwards, set the module's next `-SNAPSHOT` version, and update the version under [Installation](#installation).

If publishing succeeded but the GitHub release failed, use "Re-run failed jobs". Don't start a new run, because Maven Central doesn't accept the same version twice.

The workflow needs the repository secrets `CENTRAL_USERNAME`, `CENTRAL_PASSWORD`, `GPG_PRIVATE_KEY` (ASCII-armored) and `GPG_PASSPHRASE`.
