package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitCredentialDatabaseManager;

import java.util.logging.Level;

public class GitLogoutSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;
    private final GitCredentialDatabaseManager credentialDB;

    public GitLogoutSubcommand(JavaPlugin plugin, GitCredentialDatabaseManager credentialDB) {
        this.plugin = plugin;
        this.credentialDB = credentialDB;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                boolean deleted = credentialDB.deleteCredentials();
                sender.sendMessage(deleted ? "§aLogged out successfully." : "§eNo credentials to delete.");
            } catch (Exception e) {
                sender.sendMessage("§cFailed to delete credentials: " + e.getMessage());
                plugin.getLogger().log(Level.WARNING, "Git logout error", e);
            }
        });
    }
}
