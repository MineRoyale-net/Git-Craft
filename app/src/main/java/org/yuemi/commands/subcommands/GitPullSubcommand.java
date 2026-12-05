package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.eclipse.jgit.api.MergeResult;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitCredentialDatabaseManager;
import org.yuemi.git.GitManager;

import java.io.File;
import java.util.logging.Level;

public class GitPullSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;
    private final GitCredentialDatabaseManager credentialDB;

    public GitPullSubcommand(JavaPlugin plugin, GitCredentialDatabaseManager credentialDB) {
        this.plugin = plugin;
        this.credentialDB = credentialDB;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            File repoFolder = new File(".");

            for (String arg : args) {
                if (arg.startsWith("--path=")) {
                    repoFolder = new File(arg.substring("--path=".length()));
                }
            }

            try {
                String[] creds = credentialDB.getCredentials();
                if (creds == null) {
                    sender.sendMessage("§cNo stored credentials found. Use §e/git login§c to set them.");
                    return;
                }

                MergeResult.MergeStatus status;
                try (GitManager git = new GitManager(repoFolder)) {
                    status = git.pull(creds[0], creds[1]);
                }
                if (status == MergeResult.MergeStatus.ALREADY_UP_TO_DATE) {
                    sender.sendMessage("§aAlready up to date with origin.");
                } else {
                    sender.sendMessage("§aPulled and merged from origin (" + status + ").");
                }
            } catch (Exception e) {
                sender.sendMessage("§cGit pull failed: " + e.getMessage());
                plugin.getLogger().log(Level.WARNING, "Git pull failed", e);
            }
        });
    }
}
