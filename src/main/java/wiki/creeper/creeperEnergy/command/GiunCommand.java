package wiki.creeper.creeperEnergy.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;
import wiki.creeper.creeperEnergy.api.EnergyOperationReason;
import wiki.creeper.creeperEnergy.config.EnergyConfig;
import wiki.creeper.creeperEnergy.config.MessageService;
import wiki.creeper.creeperEnergy.api.EnergyItemType;
import wiki.creeper.creeperEnergy.service.EnergyItemService;
import wiki.creeper.creeperEnergy.service.EnergyService;
import wiki.creeper.creeperEnergy.util.Formats;
import wiki.creeper.creeperEnergy.util.Strings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;

public class GiunCommand implements CommandExecutor, TabCompleter {
    private final EnergyService energyService;
    private final EnergyItemService energyItemService;
    private final Supplier<MessageService> messages;
    private final Runnable reloadAction;
    private final Supplier<EnergyConfig> energyConfig;
    private final Logger logger;

    public GiunCommand(EnergyService energyService,
                       EnergyItemService energyItemService,
                       Supplier<MessageService> messages,
                       Supplier<EnergyConfig> energyConfig,
                       Runnable reloadAction,
                       Logger logger) {
        this.energyService = energyService;
        this.energyItemService = energyItemService;
        this.messages = messages;
        this.energyConfig = energyConfig;
        this.reloadAction = reloadAction;
        this.logger = logger;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("This command can only be used in-game.");
                return true;
            }
            if (!sender.hasPermission("giun.user")) {
                messages.get().send(sender, "not_enough_permission");
                return true;
            }
            sendStatus(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "bar":
                handleBar(sender, args);
                return true;
            case "set":
                handleSet(sender, args);
                return true;
            case "add":
                handleAdd(sender, args);
                return true;
            case "give":
                handleGive(sender, args);
                return true;
            case "reload":
                handleReload(sender);
                return true;
            default:
                sendUsage(sender);
                return true;
        }
    }

    private void sendStatus(Player player) {
        UUID uuid = player.getUniqueId();
        double current = energyService.getCurrent(uuid);
        int max = energyService.getMax(uuid);
        messages.get().send(player, "show_status", Map.of(
                "current", Formats.oneDecimal(current),
                "max", String.valueOf(max),
                "percent", Strings.formatPercent(current, max)
        ));
    }

    private void handleBar(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can toggle the action bar.");
            return;
        }
        if (!sender.hasPermission("giun.user")) {
            messages.get().send(sender, "not_enough_permission");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("Usage: /giun bar <on|off>");
            return;
        }
        String option = args[1].toLowerCase(Locale.ROOT);
        if (!option.equals("on") && !option.equals("off")) {
            sender.sendMessage("Usage: /giun bar <on|off>");
            return;
        }
        boolean enabled = option.equals("on");
        energyService.setActionBarEnabled(player.getUniqueId(), enabled);
        if (enabled) {
            messages.get().send(player, "actionbar_enabled");
            sendStatus(player);
        } else {
            messages.get().send(player, "actionbar_disabled");
        }
    }

    private void handleSet(CommandSender sender, String[] args) {
        if (!sender.hasPermission("giun.admin.set")) {
            messages.get().send(sender, "not_enough_permission");
            return;
        }
        if (args.length < 4) {
            sender.sendMessage("Usage: /giun set <player> <current|max> <value>");
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (target == null || target.getUniqueId() == null) {
            sender.sendMessage("Unknown player");
            return;
        }
        String field = args[2].toLowerCase(Locale.ROOT);
        double value;
        try {
            value = Double.parseDouble(args[3]);
        } catch (NumberFormatException ex) {
            sender.sendMessage("Invalid number");
            return;
        }
        String targetName = target.getName() != null ? target.getName() : target.getUniqueId().toString();
        if (field.equals("current")) {
            energyService.setCurrent(target.getUniqueId(), value, EnergyOperationReason.COMMAND);
            sender.sendMessage(String.format(Locale.US, "%s current energy set to %.1f", targetName, value));
            logAdmin(sender, String.format(Locale.US, "set %s current %.1f", targetName, value));
        } else if (field.equals("max")) {
            energyService.setMax(target.getUniqueId(), (int) Math.round(value), EnergyOperationReason.COMMAND);
            sender.sendMessage(String.format(Locale.US, "%s max energy set to %d", targetName, (int) Math.round(value)));
            logAdmin(sender, String.format(Locale.US, "set %s max %d", targetName, (int) Math.round(value)));
        } else {
            sender.sendMessage("Field must be current or max");
        }
    }

    private void handleAdd(CommandSender sender, String[] args) {
        if (!sender.hasPermission("giun.admin.add")) {
            messages.get().send(sender, "not_enough_permission");
            return;
        }
        if (args.length < 4) {
            sender.sendMessage("Usage: /giun add <player> <current|max> <amount>");
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (target == null || target.getUniqueId() == null) {
            sender.sendMessage("Unknown player");
            return;
        }
        String field = args[2].toLowerCase(Locale.ROOT);
        double value;
        try {
            value = Double.parseDouble(args[3]);
        } catch (NumberFormatException ex) {
            sender.sendMessage("Invalid number");
            return;
        }
        String targetName = target.getName() != null ? target.getName() : target.getUniqueId().toString();
        if (field.equals("current")) {
            energyService.addCurrent(target.getUniqueId(), value, EnergyOperationReason.COMMAND);
            sender.sendMessage(String.format(Locale.US, "%s current energy changed by %.1f", targetName, value));
            logAdmin(sender, String.format(Locale.US, "add %s current %.1f", targetName, value));
        } else if (field.equals("max")) {
            energyService.addMax(target.getUniqueId(), (int) Math.round(value), EnergyOperationReason.COMMAND);
            sender.sendMessage(String.format(Locale.US, "%s max energy changed by %d", targetName, (int) Math.round(value)));
            logAdmin(sender, String.format(Locale.US, "add %s max %d", targetName, (int) Math.round(value)));
        } else {
            sender.sendMessage("Field must be current or max");
        }
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("giun.admin.give")) {
            messages.get().send(sender, "not_enough_permission");
            return;
        }
        if (args.length < 4) {
            sender.sendMessage("Usage: /giun give <player> <shiny|faded> <amount> [nbt=true|false]");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("Player must be online to receive items");
            return;
        }
        EnergyItemType type;
        try {
            type = EnergyItemType.valueOf(args[2].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            sender.sendMessage("Type must be shiny or faded");
            return;
        }
        int amount;
        try {
            amount = Integer.parseInt(args[3]);
        } catch (NumberFormatException ex) {
            sender.sendMessage("Amount must be a number");
            return;
        }
        boolean withNbt = energyConfig.get().items().isRequireNbt();
        if (args.length >= 5) {
            String raw = args[4];
            if (raw.contains("=")) {
                raw = raw.substring(raw.indexOf('=') + 1);
            }
            withNbt = Boolean.parseBoolean(raw);
        }
        energyItemService.giveItem(target, type, amount, withNbt);
        sender.sendMessage(String.format(Locale.US, "Gave %d %s energy items to %s", amount, type.name().toLowerCase(Locale.ROOT), target.getName()));
        logAdmin(sender, String.format(Locale.US, "give %s %s x%d (nbt=%s)", target.getName(), type.name().toLowerCase(Locale.ROOT), amount, withNbt));
    }

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("giun.admin.reload")) {
            messages.get().send(sender, "not_enough_permission");
            return;
        }
        reloadAction.run();
        messages.get().send(sender, "reloaded");
        logAdmin(sender, "reloaded configuration");
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage("/giun - show status");
        sender.sendMessage("/giun bar <on|off>");
        sender.sendMessage("/giun set <player> <current|max> <value>");
        sender.sendMessage("/giun add <player> <current|max> <amount>");
        sender.sendMessage("/giun give <player> <shiny|faded> <amount>");
        sender.sendMessage("/giun reload");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            List<String> options = new ArrayList<>(Arrays.asList("bar", "set", "add", "give", "reload"));
            StringUtil.copyPartialMatches(args[0], options, completions);
            Collections.sort(completions);
            return completions;
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("bar")) {
                return StringUtil.copyPartialMatches(args[1], Arrays.asList("on", "off"), new ArrayList<>());
            }
            if (Arrays.asList("set", "add", "give").contains(args[0].toLowerCase(Locale.ROOT))) {
                List<String> names = new ArrayList<>();
                for (Player player : Bukkit.getOnlinePlayers()) {
                    names.add(player.getName());
                }
                return StringUtil.copyPartialMatches(args[1], names, new ArrayList<>());
            }
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("add"))) {
            return StringUtil.copyPartialMatches(args[2], Arrays.asList("current", "max"), new ArrayList<>());
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return StringUtil.copyPartialMatches(args[2], Arrays.asList("shiny", "faded"), new ArrayList<>());
        }
        return Collections.emptyList();
    }

    private void logAdmin(CommandSender sender, String message) {
        EnergyConfig config = energyConfig.get();
        if (config.logging().isLogAdminCommands()) {
            logger.info(String.format("[GIUN COMMAND] %s %s", sender.getName(), message));
        }
    }
}
