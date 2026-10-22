package org.yuemi.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.yuemi.commands.subcommands.GitHelpSubcommand;
import org.yuemi.git.GitCredentialDatabaseManager;

import java.util.Arrays;
import java.util.Locale;

public class GitRootCommand implements CommandExecutor {

    private final JavaPlugin plugin;
    private final SubcommandHandler handler;

    public GitRootCommand(JavaPlugin plugin, GitCredentialDatabaseManager credentialDB) {
        this.plugin = plugin;
        this.handler = new SubcommandHandler(plugin, credentialDB);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            new GitHelpSubcommand(plugin).execute(sender, args);
            return true;
        }

        String subcommand = args[0].toLowerCase(Locale.ROOT);
        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);

        handler.handle(sender, subcommand, subArgs);
        return true;
    }
}
