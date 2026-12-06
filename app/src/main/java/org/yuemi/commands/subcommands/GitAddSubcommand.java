package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.yuemi.commands.GitCommandErrors;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public class GitAddSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;

    public GitAddSubcommand(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            File repoFolder = new File(".");
            List<String> filesToAdd = new ArrayList<>();

            for (String arg : args) {
                if (arg.equals(".")) {
                    repoFolder = new File(".");
                } else if (arg.startsWith("--path=")) {
                    repoFolder = new File(arg.substring("--path=".length()));
                } else if (arg.startsWith("--include=")) {
                    filesToAdd.add(arg.substring("--include=".length()));
                } else if (!arg.startsWith("--")) {
                    filesToAdd.add(arg);
                }
            }

            File selectedRepo = repoFolder;
            try {
                if (!selectedRepo.exists() || !selectedRepo.isDirectory()) {
                    sender.sendMessage("§cInvalid path: " + selectedRepo.getAbsolutePath());
                    return;
                }

                try (GitManager git = new GitManager(selectedRepo)) {
                    if (filesToAdd.isEmpty()) {
                        git.addAll();
                        sender.sendMessage("§aStaged ALL files in: §f" + selectedRepo.getCanonicalPath());
                    } else {
                        git.addFiles(filesToAdd);
                        sender.sendMessage("§aStaged specific files in: §f" + selectedRepo.getCanonicalPath());
                        filesToAdd.forEach(f -> sender.sendMessage("§7- §f" + f));
                    }
                }
            } catch (Exception e) {
                GitCommandErrors.report(plugin, sender, "add", e);
            }
        });
    }
}
