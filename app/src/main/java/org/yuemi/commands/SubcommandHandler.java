package org.yuemi.commands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.yuemi.commands.subcommands.GitAddSubcommand;
import org.yuemi.commands.subcommands.GitBranchSubcommand;
import org.yuemi.commands.subcommands.GitCheckoutSubcommand;
import org.yuemi.commands.subcommands.GitCommitSubcommand;
import org.yuemi.commands.subcommands.GitFetchSubcommand;
import org.yuemi.commands.subcommands.GitHelpSubcommand;
import org.yuemi.commands.subcommands.GitInitSubcommand;
import org.yuemi.commands.subcommands.GitLoginSubcommand;
import org.yuemi.commands.subcommands.GitLogoutSubcommand;
import org.yuemi.commands.subcommands.GitPullSubcommand;
import org.yuemi.commands.subcommands.GitPushSubcommand;
import org.yuemi.commands.subcommands.GitRemoteSubcommand;
import org.yuemi.commands.subcommands.GitResetSubcommand;
import org.yuemi.commands.subcommands.GitStatusSubcommand;
import org.yuemi.commands.subcommands.GitWhoamiSubcommand;
import org.yuemi.git.GitCredentialDatabaseManager;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class SubcommandHandler {

    private record Registration(SubcommandExecutor executor, String permission) {
    }

    private final Map<String, Registration> commands = new HashMap<>();

    public SubcommandHandler(JavaPlugin plugin, GitCredentialDatabaseManager credentialDB) {
        register("add", new GitAddSubcommand(plugin));
        register("branch", new GitBranchSubcommand(plugin));
        register("checkout", new GitCheckoutSubcommand(plugin));
        register("commit", new GitCommitSubcommand(plugin, credentialDB));
        register("reset", new GitResetSubcommand(plugin));
        register("init", new GitInitSubcommand(plugin));
        register("remote", new GitRemoteSubcommand(plugin));
        register("status", new GitStatusSubcommand(plugin));
        register("help", new GitHelpSubcommand(plugin));
        register("push", new GitPushSubcommand(plugin, credentialDB));
        register("fetch", new GitFetchSubcommand(plugin, credentialDB));
        register("pull", new GitPullSubcommand(plugin, credentialDB));
        register("login", new GitLoginSubcommand(plugin, credentialDB));
        register("whoami", new GitWhoamiSubcommand(plugin, credentialDB));
        register("logout", new GitLogoutSubcommand(plugin, credentialDB));
    }

    public void handle(CommandSender sender, String name, String[] args) {
        Registration registration = commands.get(name.toLowerCase(Locale.ROOT));
        if (registration == null) {
            sender.sendMessage("§cUnknown subcommand: " + name);
            return;
        }

        if (!sender.hasPermission(registration.permission())) {
            sender.sendMessage("§cYou do not have permission to run /git " + name);
            return;
        }

        registration.executor().execute(sender, args);
    }

    private void register(String name, SubcommandExecutor executor) {
        commands.put(name, new Registration(executor, "gitcraft.command." + name));
    }
}
