package org.yuemi.commands;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.yuemi.git.GitCredentialDatabaseManager;

public class CommandRegistrar {

    private final JavaPlugin plugin;
    private final GitCredentialDatabaseManager credentialDB;

    public CommandRegistrar(JavaPlugin plugin, GitCredentialDatabaseManager credentialDB) {
        this.plugin = plugin;
        this.credentialDB = credentialDB;
    }

    public void registerAll() {
        PluginCommand command = plugin.getCommand("git");
        if (command == null) {
            plugin.getLogger().severe("Command 'git' is missing from plugin.yml");
            return;
        }

        command.setExecutor(new GitRootCommand(plugin, credentialDB));
    }
}
