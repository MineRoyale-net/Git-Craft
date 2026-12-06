package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.yuemi.commands.GitCommandErrors;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitCredentialDatabaseManager;
import org.yuemi.git.GitManager;

import java.io.File;
import java.sql.SQLException;
import java.util.Locale;
import java.util.logging.Level;

public class GitCommitSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;
    private final GitCredentialDatabaseManager credentialDB;

    public GitCommitSubcommand(JavaPlugin plugin, GitCredentialDatabaseManager credentialDB) {
        this.plugin = plugin;
        this.credentialDB = credentialDB;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            File repoFolder = new File(".");
            String message = "Commit from Minecraft";

            StringBuilder messageBuilder = new StringBuilder();
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg.startsWith("--path=")) {
                    repoFolder = new File(arg.substring("--path=".length()));
                } else if (arg.startsWith("--message=")) {
                    messageBuilder.append(arg.substring("--message=".length())).append(" ");
                } else if (arg.startsWith("-m=")) {
                    messageBuilder.append(arg.substring("-m=".length())).append(" ");
                } else if (arg.equals("-m") || arg.equals("--message")) {
                    for (int j = i + 1; j < args.length; j++) {
                        messageBuilder.append(args[j]).append(" ");
                    }
                    break;
                }
            }

            if (messageBuilder.length() > 0) {
                message = messageBuilder.toString().trim();
            }

            if (message.length() > 50) {
                sender.sendMessage("§cCommit message must not exceed 50 characters.");
                return;
            }

            File selectedRepo = repoFolder;
            String commitMessage = message;

            String authorName = null;
            String authorEmail = null;
            try {
                String[] creds = credentialDB.getCredentials();
                if (creds != null && !creds[0].isBlank()) {
                    authorName = creds[0];
                    authorEmail = creds.length > 2 && creds[2] != null && !creds[2].isBlank()
                            ? creds[2]
                            : toAuthorEmail(creds[0]);
                }
            } catch (SQLException e) {
                plugin.getLogger().warning("Could not read Git credentials for commit author: "
                        + GitCommandErrors.friendlyMessage(e));
            }

            if (authorName == null) {
                if (sender instanceof Player player) {
                    authorName = player.getName();
                    authorEmail = authorName.toLowerCase(Locale.ROOT) + "@server.local";
                } else {
                    authorName = "Console";
                    authorEmail = "console@localhost";
                }
            }

            try (GitManager git = new GitManager(selectedRepo)) {
                git.commit(commitMessage, authorName, authorEmail);
                sender.sendMessage("§aCommitted on §f" + git.getCurrentBranch() + "§a as §f"
                        + authorName + " §a→ §f" + commitMessage);
            } catch (Exception e) {
                GitCommandErrors.report(plugin, sender, "commit", e);
            }
        });
    }

    private static String toAuthorEmail(String username) {
        String localPart = username.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]", "-");
        return localPart + "@users.noreply.github.com";
    }
}
