package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.eclipse.jgit.api.MergeResult;
import org.yuemi.commands.GitCommandErrors;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitCredentialDatabaseManager;
import org.yuemi.git.GitManager;

import java.io.File;
import java.util.List;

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
            File selectedRepo = repoFolder;

            try {
                String[] creds = credentialDB.getCredentials();
                if (creds == null) {
                    sender.sendMessage("§cNo stored credentials found. Use §e/git login§c to set them.");
                    return;
                }

                MergeResult.MergeStatus status;
                List<String> conflicts;
                try (GitManager git = new GitManager(selectedRepo)) {
                    status = git.pull(creds[0], creds[1]);
                    conflicts = status == MergeResult.MergeStatus.CONFLICTING
                            ? git.getConflictingFiles() : List.of();
                }
                if (status == MergeResult.MergeStatus.ALREADY_UP_TO_DATE) {
                    sender.sendMessage("§aAlready up to date with origin.");
                } else if (status == MergeResult.MergeStatus.CONFLICTING) {
                    sender.sendMessage("§cPull fetched the remote changes, but Git found merge conflicts.");
                    int limit = Math.min(conflicts.size(), 8);
                    for (int i = 0; i < limit; i++) {
                        sender.sendMessage("§e- §f" + conflicts.get(i));
                    }
                    if (conflicts.size() > limit) {
                        sender.sendMessage("§7... and " + (conflicts.size() - limit) + " more file(s).");
                    }
                    sender.sendMessage("§7Edit each file, remove conflict markers, then run §f/git add <file>§7 for each file.");
                    sender.sendMessage("§7When all conflicts are staged, run §f/git commit -m=\"Merge remote changes\"§7, then §f/git push§7.");
                    sender.sendMessage("§7Do not pull again until the conflicts are resolved.");
                } else {
                    sender.sendMessage("§aPulled and merged from origin (" + status + ").");
                }
            } catch (Exception e) {
                GitCommandErrors.report(plugin, sender, "pull", e);
            }
        });
    }
}
