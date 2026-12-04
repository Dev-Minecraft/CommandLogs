package fun.devminecraft.commandlogs;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.logging.Level;

public final class CommandLogs extends JavaPlugin implements Listener {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private Path logDirectory;

    @Override public void onEnable() {
        saveDefaultConfig();
        logDirectory = getDataFolder().toPath().resolve("logs");
        try { Files.createDirectories(logDirectory); }
        catch (IOException ex) { getLogger().log(Level.SEVERE, "Cannot create log directory", ex); }
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("CommandLogs enabled. Daily audit logs: " + logDirectory);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        if (!getConfig().getBoolean("logging.players", true)) return;
        Player player = event.getPlayer();
        record(player.getName(), player.getUniqueId().toString(), roleOf(player), event.getMessage());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onConsoleCommand(ServerCommandEvent event) {
        if (!getConfig().getBoolean("logging.console", true)) return;
        CommandSender sender = event.getSender();
        if (sender instanceof Player) return;
        record(sender.getName(), "CONSOLE", getConfig().getString("roles.console-label", "CONSOLE"), event.getCommand());
    }

    private String roleOf(Player player) {
        if (player.hasPermission(getConfig().getString("roles.owner-permission", "commandlogs.role.owner"))) return getConfig().getString("roles.owner-label", "OWNER");
        if (player.hasPermission(getConfig().getString("roles.admin-permission", "commandlogs.role.admin"))) return getConfig().getString("roles.admin-label", "ADMIN");
        if (player.hasPermission(getConfig().getString("roles.staff-permission", "commandlogs.role.staff"))) return getConfig().getString("roles.staff-label", "STAFF");
        return getConfig().getString("roles.player-label", "PLAYER");
    }

    private void record(String sender, String uuid, String role, String rawCommand) {
        String command = rawCommand == null ? "" : rawCommand.strip();
        while (command.startsWith("/")) command = command.substring(1);
        if (command.isBlank()) return;
        String label = command.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if (getConfig().getStringList("logging.ignored-command-labels").stream().anyMatch(x -> x.equalsIgnoreCase(label))) return;
        boolean sensitive = getConfig().getStringList("logging.sensitive-command-labels").stream().anyMatch(x -> x.equalsIgnoreCase(label));
        String safeCommand = sensitive ? label + " [REDACTED]" : command.replaceAll("[\\r\\n\\t]", " ");
        String line = "[" + LocalDateTime.now().format(TIME) + "] [" + role + "] sender=" + sender + " uuid=" + uuid + " command=/" + safeCommand + System.lineSeparator();
        String pattern = getConfig().getString("logging.file-name", "commands-%date%.log");
        Path file = logDirectory.resolve(pattern.replace("%date%", LocalDate.now().toString())).normalize();
        if (!file.startsWith(logDirectory.normalize())) file = logDirectory.resolve("commands-" + LocalDate.now() + ".log");
        try {
            Files.createDirectories(logDirectory);
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
        } catch (IOException ex) { getLogger().log(Level.WARNING, "Could not write command audit entry", ex); }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("commandlogs.admin") && !sender.hasPermission("commandlogs.view")) {
            sender.sendMessage(color("&cBạn không có quyền dùng lệnh này.")); return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage(color("&6CommandLogs &7- &f/commandlogs reload"));
            sender.sendMessage(color("&7/commandlogs lookup [từ-khoá] [số-dòng]")); return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                if (!sender.hasPermission("commandlogs.admin")) { sender.sendMessage(color("&cThiếu quyền.")); return true; }
                reloadConfig(); sender.sendMessage(color("&aĐã tải lại config.yml."));
            }
            case "lookup" -> lookup(sender, args);
            default -> sender.sendMessage(color("&cLệnh không hợp lệ. Dùng /commandlogs help"));
        }
        return true;
    }

    private void lookup(CommandSender sender, String[] args) {
        String keyword = args.length >= 2 ? String.join(" ", Arrays.copyOfRange(args, 1, args.length)) : "";
        int limit = getConfig().getInt("search.default-lines", 30);
        if (!keyword.isBlank()) {
            String[] parts = keyword.split("\\s+");
            if (parts.length > 1 && parts[parts.length - 1].matches("\\d{1,3}")) {
                try { limit = Integer.parseInt(parts[parts.length - 1]); } catch (NumberFormatException ignored) {}
                keyword = String.join(" ", Arrays.copyOf(parts, parts.length - 1));
            }
        }
        limit = Math.max(1, Math.min(limit, getConfig().getInt("search.max-lines", 100)));
        try {
            if (!Files.exists(logDirectory)) { sender.sendMessage(color("&eChưa có log.")); return; }
            var paths = Files.list(logDirectory);
            var files = paths.filter(Files::isRegularFile).sorted((a,b) -> b.getFileName().toString().compareTo(a.getFileName().toString())).toList();
            paths.close();
            var matches = new ArrayList<String>();
            for (Path file : files) {
                var lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = lines.size() - 1; i >= 0; i--) {
                    String line = lines.get(i);
                    if (keyword.isBlank() || line.toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT))) matches.add(line);
                    if (matches.size() >= limit) break;
                }
                if (matches.size() >= limit) break;
            }
            sender.sendMessage(color("&6CommandLogs &7- &f" + matches.size() + " kết quả"));
            for (String match : matches) sender.sendMessage(color("&7" + match));
            if (matches.isEmpty()) sender.sendMessage(color("&eKhông tìm thấy kết quả."));
        } catch (IOException ex) {
            sender.sendMessage(color("&cKhông đọc được log: " + ex.getMessage()));
            getLogger().log(Level.WARNING, "Could not read command logs", ex);
        }
    }
    private String color(String text) { return ChatColor.translateAlternateColorCodes('&', text); }
}