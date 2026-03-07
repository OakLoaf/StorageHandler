package org.lushplugins.storagehandler;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.lushplugins.storagehandler.storage.Storage;
import org.lushplugins.storagehandler.storage.type.MariaDBStorage;
import org.lushplugins.storagehandler.storage.type.MySQLStorage;
import org.lushplugins.storagehandler.storage.type.SQLiteStorage;

import java.io.File;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;

public final class StorageHandler {
    private final JavaPlugin plugin;
    private final ExecutorService threads;
    private Storage storage;

    private StorageHandler(JavaPlugin plugin, int threads) {
        // Remove the jooq logo, version info and tips from logging to console
        System.setProperty("org.jooq.no-logo", "true");
        System.setProperty("org.jooq.no-tips", "true");
        System.setProperty("org.jooq.no-banner", "true");


        this.plugin = plugin;
        this.threads = Executors.newFixedThreadPool(threads);

        if (!Files.exists(plugin.getDataPath().resolve("storage.yml"))) {
            plugin.saveResource("storage.yml", false);
            plugin.getLogger().info("File Created: storage.yml");
        }
    }

    public JavaPlugin plugin() {
        return plugin;
    }

    public void shutdown() {
        if (storage != null) {
            runAsync(storage::shutdown);
        }
    }

    public void reload() {
        shutdown();

        FileConfiguration config = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "storage.yml"));
        String storageType = config.getString("type");
        if (storageType == null) {
            plugin.getLogger().severe("No storage type is defined");
            return;
        }

        switch (storageType) {
            case "mysql" -> storage = new MySQLStorage();
            case "mariadb" -> storage = new MariaDBStorage();
            case "sqlite" -> storage = new SQLiteStorage(plugin.getDataPath().resolve("data.db"));
            default -> {
                plugin.getLogger().severe(String.format("'%s' is not a valid storage type", storageType));
                return;
            }
        }

        runAsync(() -> storage.setup(config));
    }

    public <T> CompletableFuture<T> query(Function<DSLContext, T> function) {
        return runAsync(() -> {
            try (Connection conn = storage.conn()) {
                DSLContext context = DSL.using(conn, storage.dialect());
                return function.apply(context);
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        });
    }

    public CompletableFuture<Void> execute(Consumer<DSLContext> function) {
        return runAsync(() -> {
            try (Connection conn = storage.conn()) {
                DSLContext context = DSL.using(conn, storage.dialect());
                function.accept(context);
            } catch (SQLException e) {
                throw new RuntimeException(e);
            }
        });
    }

    private <T> CompletableFuture<T> runAsync(Callable<T> callable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        threads.submit(() -> {
            try {
                future.complete(callable.call());
            } catch (Throwable e) {
                plugin.getLogger().log(Level.SEVERE, "Caught error: ", e);
                future.completeExceptionally(e);
            }
        });
        return future;
    }

    private CompletableFuture<Void> runAsync(Runnable runnable) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        threads.submit(() -> {
            try {
                runnable.run();
                future.complete(null);
            } catch (Throwable e) {
                plugin.getLogger().log(Level.SEVERE, "Caught error: ", e);
                future.completeExceptionally(e);
            }
        });
        return future;
    }

    public static Builder builder(JavaPlugin plugin) {
        return new Builder(plugin);
    }

    public static class Builder {
        private final JavaPlugin plugin;
        private int threads = 1;

        private Builder(JavaPlugin plugin) {
            this.plugin = plugin;
        }

        public Builder threads(int threads) {
            this.threads = threads;
            return this;
        }

        public StorageHandler build() {
            return new StorageHandler(plugin, threads);
        }
    }
}
