package org.lushplugins.storagehandler;

import org.bukkit.plugin.java.JavaPlugin;

public final class StorageHandler extends JavaPlugin {
    private static StorageHandler plugin;

    @Override
    public void onLoad() {
        plugin = this;
    }

    @Override
    public void onEnable() {
        // Enable implementation
    }

    @Override
    public void onDisable() {
        // Disable implementation
    }

    public static StorageHandler getInstance() {
        return plugin;
    }
}
