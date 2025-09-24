package wiki.creeper.creeperEnergy.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import wiki.creeper.creeperEnergy.util.Strings;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class Messages {
    private final Map<String, String> values = new HashMap<>();
    private String prefix = "";

    public void load(File dataFolder, String resourcePath) throws IOException {
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            throw new IOException("Unable to create data folder: " + dataFolder.getAbsolutePath());
        }
        File file = new File(dataFolder, resourcePath);
        if (!file.exists()) {
            try (InputStream in = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
                if (in == null) {
                    throw new IOException("Resource not found: " + resourcePath);
                }
                FileConfiguration resourceConfig = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
                resourceConfig.save(file);
            }
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        this.values.clear();
        for (String key : config.getKeys(false)) {
            String value = config.getString(key, "");
            values.put(key, value);
        }
        this.prefix = Strings.color(values.getOrDefault("prefix", ""));
    }

    public String raw(String key) {
        return values.getOrDefault(key, "");
    }

    public String prefix() {
        return prefix;
    }
}
