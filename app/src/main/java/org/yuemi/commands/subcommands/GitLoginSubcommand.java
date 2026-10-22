package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitCredentialDatabaseManager;

import java.util.logging.Level;

public class GitLoginSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;
    private final GitCredentialDatabaseManager credentialDB;

    public GitLoginSubcommand(JavaPlugin plugin, GitCredentialDatabaseManager credentialDB) {
        this.plugin = plugin;
        this.credentialDB = credentialDB;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            String username = null;
            String token = null;
            String email = null;

            for (String arg : args) {
                if (arg.startsWith("--username=")) {
                    username = arg.substring("--username=".length());
                } else if (arg.startsWith("--token=")) {
                    token = arg.substring("--token=".length());
                } else if (arg.startsWith("--email=")) {
                    email = arg.substring("--email=".length()).trim();
                }
            }

            if (username == null || token == null) {
                sender.sendMessage("§cUsage: /git login --username=<user> --token=<token> [--email=<email>]");
                return;
            }

            if (email != null && email.isBlank()) {
                email = null;
            }

            try {
                boolean replaced = credentialDB.saveCredentials(username, token, email, true);
                sender.sendMessage("§aGit credentials " + (replaced ? "updated" : "saved") + " securely.");
                sender.sendMessage("§7Commits and pushes will now use §f" + username + "§7.");
                if (email == null) {
                    sender.sendMessage("§eTip: add §f--email=<your GitHub email>§e so commits are linked to your account.");
                } else {
                    sender.sendMessage("§7Commit author: §f" + username + " <" + email + ">");
                }
            } catch (Exception e) {
                sender.sendMessage("§cFailed to save credentials: " + e.getMessage());
                plugin.getLogger().log(Level.WARNING, "Git login error", e);
            }
        });
    }
}
