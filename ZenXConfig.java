package dev.zenx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent settings, stored in config/zenx.json. Every feature is OFF by default. */
public final class ZenXConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ZenXConfig instance;

    public boolean pearlCatch = false;
    public boolean spearLunge = false;
    public boolean autoMace = false;
    public boolean showMenuButton = true;

    /** 1 (slowest) .. 10 (fastest). */
    public int activationSpeed = 8;
    /** Minimum height above ground (blocks) for the automatic mace smash. */
    public double minSmashHeight = 2.0;
    /** Advanced: assumed velocity (blocks/tick) a Wind Charge burst gives the player. */
    public double boostStrength = 1.25;

    private ZenXConfig() {
    }

    public static ZenXConfig get() {
        if (instance == null) {
            load();
        }
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("zenx.json");
    }

    public static synchronized void load() {
        ZenXConfig loaded = null;
        Path f = file();
        if (Files.exists(f)) {
            try (Reader r = Files.newBufferedReader(f)) {
                loaded = GSON.fromJson(r, ZenXConfig.class);
            } catch (Exception e) {
                ZenXClient.LOGGER.warn("Could not read zenx.json, using defaults", e);
            }
        }
        if (loaded == null) {
            loaded = new ZenXConfig();
        }
        loaded.clamp();
        instance = loaded;
        if (!Files.exists(f)) {
            loaded.save();
        }
    }

    public synchronized void save() {
        Path f = file();
        try {
            Files.createDirectories(f.getParent());
            Files.writeString(f, GSON.toJson(this));
        } catch (IOException e) {
            ZenXClient.LOGGER.warn("Could not write zenx.json", e);
        }
    }

    public void clamp() {
        activationSpeed = Math.max(1, Math.min(10, activationSpeed));
        if (Double.isNaN(minSmashHeight)) {
            minSmashHeight = 2.0;
        }
        minSmashHeight = Math.max(2.0, Math.min(30.0, minSmashHeight));
        if (Double.isNaN(boostStrength)) {
            boostStrength = 1.25;
        }
        boostStrength = Math.max(0.5, Math.min(2.5, boostStrength));
    }

    /** Extra ticks of reaction delay derived from the activation speed: 0 (fast) .. 3 (slow). */
    public int delayTicks() {
        return (10 - activationSpeed) / 3;
    }
}
