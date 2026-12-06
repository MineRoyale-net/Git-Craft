package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.eclipse.jgit.api.errors.CheckoutConflictException;
import org.eclipse.jgit.api.errors.RefNotFoundException;
import org.yuemi.commands.GitCommandErrors;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public class GitCheckoutSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;

    public GitCheckoutSubcommand(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            File repoFolder = new File(".");
            boolean create = false;
            List<String> names = new ArrayList<>();

            for (String arg : args) {
                if (arg.startsWith("--path=")) {
                    repoFolder = new File(arg.substring("--path=".length()));
                } else if (arg.equals("-b") || arg.equals("--create")) {
                    create = true;
                } else if (arg.startsWith("-b=")) {
                    create = true;
                    names.add(arg.substring("-b=".length()));
                } else if (arg.startsWith("--create=")) {
                    create = true;
                    names.add(arg.substring("--create=".length()));
                } else if (arg.startsWith("-")) {
                    sendUsage(sender);
                    return;
                } else {
                    names.add(arg);
                }
            }
            File selectedRepo = repoFolder;

            if (names.isEmpty() || names.size() > 2 || (!create && names.size() > 1)) {
                sendUsage(sender);
                return;
            }

            String branch = names.get(0);
            String startPoint = names.size() == 2 ? names.get(1) : null;

            try (GitManager git = new GitManager(selectedRepo)) {
                if (create) {
                    git.createAndCheckout(branch, startPoint);
                    sender.sendMessage("§aCreated and switched to branch §f" + branch + "§a.");
                } else {
                    boolean tracked = git.checkout(branch);
                    String current = git.getCurrentBranch();
                    if (tracked) {
                        sender.sendMessage("§aCreated local branch §f" + current
                                + "§a tracking §forigin/" + current + "§a.");
                    } else {
                        sender.sendMessage("§aSwitched to branch §f" + current + "§a.");
                    }
                }
            } catch (CheckoutConflictException e) {
                sender.sendMessage("§cCannot switch branches: uncommitted changes would be overwritten.");
                sender.sendMessage("§7Commit or reset your changes, then try again.");
            } catch (RefNotFoundException | IllegalArgumentException e) {
                sender.sendMessage("§c" + e.getMessage());
            } catch (Exception e) {
                GitCommandErrors.report(plugin, sender, "checkout", e);
            }
        });
    }

    private static void sendUsage(CommandSender sender) {
        sender.sendMessage("§cUsage: /git checkout <branch> [--path=<dir>]");
        sender.sendMessage("§c       /git checkout -b <new-branch> [start-point] [--path=<dir>]");
    }
}
