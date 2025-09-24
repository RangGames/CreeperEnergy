package wiki.creeper.creeperEnergy.config;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import wiki.creeper.creeperEnergy.util.Strings;

import java.util.Collections;
import java.util.Map;

public class MessageService {
    private final Messages messages;

    public MessageService(Messages messages) {
        this.messages = messages;
    }

    public void send(CommandSender sender, String key) {
        send(sender, key, Collections.emptyMap());
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        String formatted = format(key, placeholders);
        if (formatted.isEmpty()) {
            return;
        }
        Component component = Strings.coloredComponent(formatted);
        sender.sendMessage(component);
    }

    public String format(String key, Map<String, String> placeholders) {
        String raw = messages.raw(key);
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String result = raw.replace("%prefix%", messages.prefix());
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace("%" + entry.getKey() + "%", entry.getValue());
        }
        return result;
    }

    public String prefix() {
        return messages.prefix();
    }
}
