package org.yuemi.commands.subcommands;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.eclipse.jgit.api.errors.CannotDeleteCurrentBranchException;
import org.eclipse.jgit.api.errors.NotMergedException;
import org.eclipse.jgit.api.errors.RefAlreadyExistsException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.yuemi.commands.SubcommandExecutor;
import org.yuemi.git.GitManager;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;

public class GitBranchSubcommand implements SubcommandExecutor {

    private final JavaPlugin plugin;

    public GitBranchSubcommand(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            File repoFolder = new File(".");
            boolean all = false;
            boolean remoteOnly = false;
            boolean delete = false;
            boolean force = false;
            List<String> names = new ArrayList<>();

            for (String arg : args) {
                if (arg.startsWith("--path=")) {
                    repoFolder = new File(arg.substring("--path=".length()));
                } else if (arg.equals("-a") || arg.equals("--all")) {
                    all = true;
                } else if (arg.equals("-r") || arg.equals("--remote")) {
                    remoteOnly = true;
                } else if (arg.equals("-d") || arg.equals("--delete")) {
                    delete = true;
                } else if (arg.equals("-D") || arg.equals("--force-delete")) {
                    delete = true;
                    force = true;
                } else if (arg.startsWith("-")) {
                    sendUsage(sender);
                    return;
                } else {
                    names.add(arg);
                }
            }

            if (delete && (all || remoteOnly)) {
                sendUsage(sender);
                return;
            }

            try (GitManager git = new GitManager(repoFolder)) {
                if (delete) {
                    if (names.isEmpty()) {
                        sendUsage(sender);
                        return;
                    }
                    deleteBranches(sender, git, names, force);
                    return;
                }

                if (!names.isEmpty()) {
                    if (all || remoteOnly || names.size() > 2) {
                        sendUsage(sender);
                        return;
                    }
                    createBranch(sender, git, names.get(0), names.size() == 2 ? names.get(1) : null);
                    return;
                }

                listBranches(sender, git, all, remoteOnly);
            } catch (Exception e) {
                sender.sendMessage("§cGit branch failed: " + e.getMessage());
                plugin.getLogger().log(Level.WARNING, "Git branch failed", e);
            }
        });
    }

    private void deleteBranches(CommandSender sender, GitManager git, List<String> names, boolean force) {
        for (String name : names) {
            try {
                git.deleteBranch(name, force);
                sender.sendMessage("§aDeleted branch §f" + name + "§a.");
            } catch (CannotDeleteCurrentBranchException e) {
                sender.sendMessage("§cCannot delete the current branch: §f" + name);
            } catch (NotMergedException e) {
                sender.sendMessage("§cBranch §f" + name
                        + "§c is not fully merged. Use §f/git branch -D " + name + "§c to force delete.");
            } catch (Exception e) {
                sender.sendMessage("§cCould not delete branch §f" + name + "§c: " + e.getMessage());
                plugin.getLogger().log(Level.WARNING, "Git branch delete failed for " + name, e);
            }
        }
    }

    private void createBranch(CommandSender sender, GitManager git, String name, String startPoint) {
        try {
            git.createBranch(name, startPoint);
            sender.sendMessage("§aCreated branch §f" + name + "§a.");
        } catch (RefAlreadyExistsException e) {
            sender.sendMessage("§cBranch already exists: §f" + name);
        } catch (Exception e) {
            sender.sendMessage("§cCould not create branch §f" + name + "§c: " + e.getMessage());
            plugin.getLogger().log(Level.WARNING, "Git branch create failed", e);
        }
    }

    private void listBranches(CommandSender sender, GitManager git, boolean all, boolean remoteOnly) throws Exception {
        List<Ref> branches = git.listBranches(all, remoteOnly).stream()
                .filter(ref -> !ref.getName().endsWith("/HEAD"))
                .sorted(Comparator.comparing(GitBranchSubcommand::displayName))
                .toList();
        if (branches.isEmpty()) {
            sender.sendMessage("§eNo branches found.");
            return;
        }

        String current = git.getCurrentBranch();
        sender.sendMessage("§2==== Git Branches ====");
        int limit = sender instanceof Player ? 20 : Integer.MAX_VALUE;
        int shown = 0;
        for (Ref ref : branches) {
            if (shown >= limit) {
                break;
            }
            String name = displayName(ref);
            boolean isCurrent = ref.getName().startsWith(Constants.R_HEADS) && name.equals(current);
            sender.sendMessage((isCurrent ? "§a* §f" : "§7  ") + name);
            shown++;
        }
        if (branches.size() > limit) {
            sender.sendMessage("§7... and " + (branches.size() - limit) + " more.");
        }
    }

    private static String displayName(Ref ref) {
        String name = ref.getName();
        if (name.startsWith(Constants.R_HEADS)) {
            return name.substring(Constants.R_HEADS.length());
        }
        if (name.startsWith(Constants.R_REMOTES)) {
            return name.substring(Constants.R_REMOTES.length());
        }
        return name;
    }

    private static void sendUsage(CommandSender sender) {
        sender.sendMessage("§cUsage: /git branch [-a|-r] [--path=<dir>]");
        sender.sendMessage("§c       /git branch <name> [start-point] [--path=<dir>]");
        sender.sendMessage("§c       /git branch -d|-D <name> [--path=<dir>]");
    }
}
