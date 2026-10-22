package org.yuemi;

import org.bukkit.plugin.java.JavaPlugin;
import org.bstats.bukkit.Metrics;
import org.yuemi.commands.CommandRegistrar;
import org.yuemi.git.GitCredentialDatabaseManager;
import org.yuemi.git.H2PasswordProvider;

import java.util.logging.Level;

public class App extends JavaPlugin {

    private GitCredentialDatabaseManager credentialDB;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        try {
            H2PasswordProvider provider = new H2PasswordProvider(getDataFolder());
            String[] passwords = provider.getOrGeneratePasswords();

            credentialDB = new GitCredentialDatabaseManager(getDataFolder(), passwords[0], passwords[1], getLogger());
            new CommandRegistrar(this, credentialDB).registerAll();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Failed to initialize Git Craft", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        setupMetrics();
        getLogger().info("Git Craft Plugin enabled.");
    }

    @Override
    public void onDisable() {
        if (credentialDB != null) {
            credentialDB.close();
        }
        getLogger().info("Git Craft Plugin disabled.");
    }

    private void setupMetrics() {
        int pluginId = 26264;
        new Metrics(this, pluginId);
    }
}
