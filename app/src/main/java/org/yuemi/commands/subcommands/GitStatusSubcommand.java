package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.eclipse.jgit.api.Status;
import org.yuemi.commands.GitCommandErrors;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public class GitStatusSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;

    public GitStatusSubcommand(JavaPlugin plugin) {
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
                Status status = git.getStatus();
                sender.sendMessage("§aOn branch §f" + git.getCurrentBranch());

                List<String> changes = new ArrayList<>();
                status.getAdded().forEach(file -> changes.add("§aStaged: §7" + file));
                status.getModified().forEach(file -> changes.add("§6Modified: §7" + file));
                status.getRemoved().forEach(file -> changes.add("§cRemoved: §7" + file));
                status.getMissing().forEach(file -> changes.add("§cMissing: §7" + file));
                status.getUntracked().forEach(file -> changes.add("§fUntracked: §7" + file));

                if (changes.isEmpty()) {
                    sender.sendMessage("§aClean working directory.");
                    return;
                }

                if (sender instanceof Player) {
                    changes.stream().limit(10).forEach(sender::sendMessage);
                    if (changes.size() > 10) {
                        sender.sendMessage("§7... and " + (changes.size() - 10) + " more.");
                    }
                } else {
                    changes.forEach(sender::sendMessage);
                }
            } catch (Exception e) {
                GitCommandErrors.report(plugin, sender, "status", e);
            }
        });
    }
}
