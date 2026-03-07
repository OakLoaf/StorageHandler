package org.lushplugins.storagehandler.storage;

import org.bukkit.configuration.ConfigurationSection;
import org.jooq.SQLDialect;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

public abstract class Storage {
    private DataSource dataSource;

    public abstract SQLDialect dialect();

    public void setup(ConfigurationSection config) {
        this.dataSource = setupDataSource(config);
        test();
    }

    public abstract DataSource setupDataSource(ConfigurationSection config);

    public Connection conn() {
        try {
            return dataSource.getConnection();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void test() {
        try (Connection conn = conn()) {
            if (!conn.isValid(30)) {
                throw new SQLException("Could not establish database connection.");
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void shutdown() {
    }
}
