package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.eclipse.jgit.api.ResetCommand.ResetType;
import org.yuemi.commands.GitCommandErrors;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitManager;

import java.io.File;
import java.util.logging.Level;

public class GitResetSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;

    public GitResetSubcommand(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            File repoFolder = new File(".");
            String fileToReset = null;
            boolean hard = false;

            for (String arg : args) {
                if (arg.equalsIgnoreCase("--hard")) {
                    hard = true;
                } else if (arg.startsWith("--path=")) {
                    repoFolder = new File(arg.substring("--path=".length()));
                } else if (!arg.startsWith("--")) {
                    fileToReset = arg;
                }
            }
            File selectedRepo = repoFolder;

            try (GitManager git = new GitManager(selectedRepo)) {
                if (hard) {
                    git.reset(ResetType.HARD);
                    sender.sendMessage("§cHard reset performed.");
                } else if (fileToReset != null) {
                    git.resetFile(fileToReset);
                    sender.sendMessage("§aUnstaged file: §f" + fileToReset);
                } else {
                    git.reset(ResetType.MIXED);
                    sender.sendMessage("§aReset staged changes.");
                }
            } catch (Exception e) {
                GitCommandErrors.report(plugin, sender, "reset", e);
            }
        });
    }
}
