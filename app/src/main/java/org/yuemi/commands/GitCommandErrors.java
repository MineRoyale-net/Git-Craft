package org.yuemi.commands;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;

/** Keeps routine Git failures readable in chat and the server console. */
public final class GitCommandErrors {

    private static final int MAX_MESSAGE_LENGTH = 240;

    private GitCommandErrors() {
    }

    public static void report(JavaPlugin plugin, CommandSender sender, String operation, Exception error) {
        String detail = friendlyMessage(error);
        String chatMessage = "§cGit " + operation + " failed: " + detail;

        if (plugin.getServer().isPrimaryThread()) {
            sender.sendMessage(chatMessage);
        } else {
            plugin.getServer().getScheduler().runTask(plugin, () -> sender.sendMessage(chatMessage));
        }
        // Expected Git/network/input failures are common user errors; avoid dumping a full stack trace.
        plugin.getLogger().warning("Git " + operation + " failed: " + detail);
    }

    public static String friendlyMessage(Throwable error) {
        Throwable current = error;
        String message = null;
        while (current != null) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                message = current.getMessage();
                if (message.length() > MAX_MESSAGE_LENGTH) {
                    message = message.substring(0, MAX_MESSAGE_LENGTH - 3) + "...";
                }
                break;
            }
            current = current.getCause();
        }

        if (message == null) {
            String type = error.getClass().getSimpleName();
            return type.isBlank() ? "Unexpected error. Check the server log." : type + ". Check the server log.";
        }

        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("authentication not supported") || lower.contains("authentication failed")
                || lower.contains("not authorized") || lower.contains("auth fail")) {
            return "Authentication failed. Check /git login and confirm the token has repository access.";
        }
        if (lower.contains("not permitted") || lower.contains("permission denied")) {
            return "Permission denied by the remote. Check repository access and token permissions.";
        }
        return message.replace('\n', ' ').replace('\r', ' ');
    }
}
