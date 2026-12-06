package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.yuemi.commands.GitCommandErrors;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitManager;

import java.io.File;
import java.util.logging.Level;

public class GitInitSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;

    public GitInitSubcommand(JavaPlugin plugin) {
        this.plugin = plugin;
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

            try (GitManager git = new GitManager(selectedRepo)) {
                git.initRepo(plugin);
                sender.sendMessage("§aInitialized Git repository at: §f" + selectedRepo.getAbsolutePath());
            } catch (Exception e) {
                GitCommandErrors.report(plugin, sender, "init", e);
            }
        });
    }
}
