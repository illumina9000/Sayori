/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  lombok.Generated
 */
package ddlc.yuri.api.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ddlc.yuri.api.config.BindsConfig;
import ddlc.yuri.api.config.Config;
import ddlc.yuri.api.config.VisualsConfig;
import ddlc.yuri.modules.impl.render.NotifyModule;
import ddlc.yuri.utils.misc.Manager;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import org.apache.commons.io.FilenameUtils;

public final class ConfigManager
extends Manager<Config> {
    private static ConfigManager instance;
    private final BindsConfig bindsConfig;
    private final List<VisualsConfig> visualsConfigs = new ArrayList<VisualsConfig>();
    public static final File CONFIGS_DIR;
    public static final File VISUALS_DIR;
    public static final String EXTENSION = ".json";
    public static final String DEFAULT_PROFILE = "default";

    public ConfigManager() {
        super(ConfigManager.loadConfigs());
        boolean bl;
        instance = this;
        if (!CONFIGS_DIR.exists()) {
            bl = CONFIGS_DIR.mkdirs();
        }
        if (!VISUALS_DIR.exists()) {
            bl = VISUALS_DIR.mkdirs();
        }
        ConfigManager.migrateLegacyVisuals();
        this.bindsConfig = new BindsConfig();
        this.loadVisualsProfiles();
    }

    private static void migrateLegacyVisuals() {
        File legacy = new File("Yuri", "visuals.json");
        File migrated = new File(VISUALS_DIR, "default.json");
        if (!legacy.exists() || migrated.exists()) {
            return;
        }
        try {
            Files.move(legacy.toPath(), migrated.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (Exception exception) {
            // empty catch block
        }
    }

    private void loadVisualsProfiles() {
        File[] files = VISUALS_DIR.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (!FilenameUtils.getExtension(file.getName()).equals("json")) continue;
            this.visualsConfigs.add(new VisualsConfig(FilenameUtils.removeExtension(file.getName())));
        }
    }

    public VisualsConfig findVisuals(String visualsName) {
        if (visualsName == null) {
            return null;
        }
        for (VisualsConfig visualsConfig : this.visualsConfigs) {
            if (!visualsConfig.getName().equalsIgnoreCase(visualsName)) continue;
            return visualsConfig;
        }
        if (new File(VISUALS_DIR, visualsName + EXTENSION).exists()) {
            VisualsConfig visualsConfig = new VisualsConfig(visualsName);
            this.visualsConfigs.add(visualsConfig);
            return visualsConfig;
        }
        return null;
    }

    public boolean loadVisuals(String visualsName) {
        VisualsConfig visualsConfig = this.findVisuals(visualsName);
        if (visualsConfig == null) {
            return false;
        }
        boolean loaded;
        NotifyModule.beginBulk();
        try {
            loaded = visualsConfig.loadFromFile();
        }
        finally {
            NotifyModule.endBulk();
        }
        if (loaded) {
            NotifyModule.onProfile(true, "Loaded", visualsConfig.getName());
        }
        return loaded;
    }

    public boolean saveVisuals(String visualsName) {
        if (visualsName == null) {
            return false;
        }
        VisualsConfig visualsConfig = this.findVisuals(visualsName);
        if (visualsConfig == null) {
            visualsConfig = new VisualsConfig(visualsName);
            this.visualsConfigs.add(visualsConfig);
        }
        boolean saved = visualsConfig.saveToFile();
        if (saved) {
            NotifyModule.onProfile(true, "Saved", visualsConfig.getName());
        }
        return saved;
    }

    public boolean deleteVisuals(String visualsName) {
        VisualsConfig visualsConfig = this.findVisuals(visualsName);
        if (visualsConfig == null) {
            return false;
        }
        File file = visualsConfig.getFile();
        this.visualsConfigs.remove(visualsConfig);
        boolean deleted = file.exists() && file.delete();
        if (deleted) {
            NotifyModule.onProfile(true, "Deleted", visualsConfig.getName());
        }
        return deleted;
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    public boolean loadConfig(String configName) {
        if (configName == null) {
            return false;
        }
        Config config = this.findConfig(configName);
        if (config == null) {
            return false;
        }
        try (FileReader reader = new FileReader(config.getFile());){
            JsonParser parser = new JsonParser();
            JsonObject object = (JsonObject)parser.parse(reader);
            NotifyModule.beginBulk();
            try {
                config.load(object);
            }
            finally {
                NotifyModule.endBulk();
            }
        }
        catch (Exception e) {
            return false;
        }
        NotifyModule.onProfile(false, "Loaded", config.getName());
        return true;
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    public boolean saveConfig(String configName) {
        if (configName == null) {
            return false;
        }
        Config config = this.findConfig(configName);
        if (config == null) {
            Config newConfig = config = new Config(configName);
            this.getElements().add(newConfig);
        }
        String contentPrettyPrint = new GsonBuilder().setPrettyPrinting().create().toJson(config.save());
        try (FileWriter writer = new FileWriter(config.getFile());){
            writer.write(contentPrettyPrint);
        }
        catch (IOException e) {
            return false;
        }
        NotifyModule.onProfile(false, "Saved", config.getName());
        return true;
    }

    public Config findConfig(String configName) {
        if (configName == null) {
            return null;
        }
        for (Config config : this.getElements()) {
            if (!config.getName().equalsIgnoreCase(configName)) continue;
            return config;
        }
        if (new File(CONFIGS_DIR, configName + EXTENSION).exists()) {
            return new Config(configName);
        }
        return null;
    }

    public boolean deleteConfig(String configName) {
        if (configName == null) {
            return false;
        }
        Config config = this.findConfig(configName);
        if (config != null) {
            File f = config.getFile();
            this.getElements().remove(config);
            boolean deleted = f.exists() && f.delete();
            if (deleted) {
                NotifyModule.onProfile(false, "Deleted", config.getName());
            }
            return deleted;
        }
        return false;
    }

    private static ArrayList<Config> loadConfigs() {
        ArrayList<Config> loadedConfigs = new ArrayList<Config>();
        File[] files = CONFIGS_DIR.listFiles();
        if (files != null) {
            for (File file : files) {
                if (!FilenameUtils.getExtension(file.getName()).equals("json")) continue;
                loadedConfigs.add(new Config(FilenameUtils.removeExtension(file.getName())));
            }
        }
        return loadedConfigs;
    }

    @Generated
    public static ConfigManager getInstance() {
        return instance;
    }

    @Generated
    public BindsConfig getBindsConfig() {
        return this.bindsConfig;
    }

    @Generated
    public List<VisualsConfig> getVisualsConfigs() {
        return this.visualsConfigs;
    }

    static {
        CONFIGS_DIR = new File("Yuri", "configs");
        VISUALS_DIR = new File("Yuri", "visuals");
    }
}

