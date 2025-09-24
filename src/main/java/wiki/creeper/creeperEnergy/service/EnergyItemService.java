package wiki.creeper.creeperEnergy.service;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import wiki.creeper.creeperEnergy.api.EnergyOperationReason;
import wiki.creeper.creeperEnergy.config.EnergyConfig;
import wiki.creeper.creeperEnergy.config.MessageService;
import wiki.creeper.creeperEnergy.api.EnergyItemType;
import wiki.creeper.creeperEnergy.api.event.EnergyItemUseEvent;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class EnergyItemService {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private final Plugin plugin;
    private final EnergyConfig config;
    private final MessageService messages;
    private final EnergyService energyService;
    private final NamespacedKey itemTypeKey;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public EnergyItemService(Plugin plugin, EnergyConfig config, MessageService messages, EnergyService energyService) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.energyService = energyService;
        this.itemTypeKey = new NamespacedKey(plugin, "giun_type");
    }

    public boolean handleInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return false;
        }
        ItemStack item = event.getItem();
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        EnergyItemType type = identify(item);
        if (type == null) {
            return false;
        }
        Player player = event.getPlayer();
        if (!isUsageAllowed(player)) {
            messages.send(player, "invalid_world");
            event.setCancelled(true);
            return true;
        }
        if (!checkCooldown(player)) {
            messages.send(player, "cooldown");
            event.setCancelled(true);
            return true;
        }
        boolean consumed = processUse(player, item, type);
        if (consumed) {
            event.setCancelled(true);
        }
        return consumed;
    }

    private boolean isUsageAllowed(Player player) {
        World world = player.getWorld();
        if (config.restrictions().getWorldsBlacklist().contains(world.getName())) {
            return false;
        }
        Set<GameMode> blocked = config.restrictions().getGamemodeBlacklist();
        return !blocked.contains(player.getGameMode());
    }

    private boolean checkCooldown(Player player) {
        long cooldown = config.items().getUseCooldownMs();
        if (cooldown <= 0) {
            return true;
        }
        long now = System.currentTimeMillis();
        Long last = cooldowns.get(player.getUniqueId());
        if (last != null && now - last < cooldown) {
            return false;
        }
        cooldowns.put(player.getUniqueId(), now);
        return true;
    }

    private boolean processUse(Player player, ItemStack stack, EnergyItemType type) {
        UUID uuid = player.getUniqueId();
        energyService.getProfileOrCreate(uuid);
        EnergyConfig.ItemSection itemConfig = config.items();
        EnergyConfig.EnergyItemDefinition definition = type == EnergyItemType.SHINY ? itemConfig.getShiny() : itemConfig.getFaded();

        int beforeMax = energyService.getMax(uuid);
        if (beforeMax >= config.energy().getHardMaxMax()) {
            messages.send(player, "max_cap_reached");
            return false;
        }

        int addAmount = Math.max(1, definition.getAddOnSuccess());
        boolean consumeOnAttempt = itemConfig.getConsumePolicy().consumeOnAttempt();
        ItemStack backup = stack.clone();
        if (consumeOnAttempt) {
            consumeOne(player, stack);
        }

        double successRoll = ThreadLocalRandom.current().nextDouble();
        boolean success = successRoll < definition.getSuccessChance();
        double decreaseRoll = ThreadLocalRandom.current().nextDouble();
        boolean decrease = !success && definition.getFailure().hasDecrease() && decreaseRoll < definition.getFailure().getDecreaseChance();

        EnergyItemUseEvent useEvent = new EnergyItemUseEvent(
                uuid,
                type,
                successRoll,
                definition.getSuccessChance(),
                decreaseRoll,
                definition.getFailure().getDecreaseChance(),
                addAmount,
                definition.getFailure().getDecreaseAmount(),
                success,
                decrease
        );
        plugin.getServer().getPluginManager().callEvent(useEvent);
        if (useEvent.isCancelled()) {
            if (consumeOnAttempt) {
                restoreOne(player, backup);
            }
            return false;
        }
        success = useEvent.isSuccess();
        decrease = useEvent.isDecreased();

        boolean appliedChange = false;
        int deltaApplied = 0;
        int failureDecreaseAmount = definition.getFailure().getDecreaseAmount();
        if (success) {
            energyService.addMax(uuid, addAmount, EnergyOperationReason.ITEM);
            int after = energyService.getMax(uuid);
            if (after > beforeMax) {
                appliedChange = true;
                deltaApplied = after - beforeMax;
                beforeMax = after;
            } else {
                success = false;
            }
        } else if (decrease) {
            if (beforeMax <= config.energy().getHardMinMax()) {
                decrease = false;
            } else {
                energyService.addMax(uuid, -failureDecreaseAmount, EnergyOperationReason.ITEM);
                int after = energyService.getMax(uuid);
                if (after < beforeMax) {
                    appliedChange = true;
                    deltaApplied = beforeMax - after;
                    beforeMax = after;
                } else {
                    decrease = false;
                }
            }
        }

        if (!consumeOnAttempt && success) {
            consumeOne(player, stack);
        }

        sendFeedback(player, type, success, decrease, deltaApplied == 0 ? addAmount : deltaApplied);
        if (config.logging().isLogItemUse()) {
            plugin.getLogger().info(() -> String.format(Locale.US, "%s used %s energy item: success=%s decrease=%s", player.getName(), type, success, decrease));
        }
        return true;
    }

    private void consumeOne(Player player, ItemStack stack) {
        int amount = stack.getAmount();
        if (amount <= 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            stack.setAmount(amount - 1);
            player.getInventory().setItemInMainHand(stack);
        }
    }

    private void restoreOne(Player player, ItemStack backup) {
        player.getInventory().setItemInMainHand(backup);
    }

    private void sendFeedback(Player player, EnergyItemType type, boolean success, boolean decrease, int delta) {
        if (success) {
            playSound(player, config.ui().sounds().getSuccess());
            int max = energyService.getMax(player.getUniqueId());
            messages.send(player, "use_success", Map.of(
                    "delta", String.valueOf(delta),
                    "max", String.valueOf(max)
            ));
            return;
        }
        if (decrease) {
            playSound(player, config.ui().sounds().getFail());
            int max = energyService.getMax(player.getUniqueId());
            messages.send(player, "use_fail_decrease", Map.of(
                    "delta", String.valueOf(delta),
                    "max", String.valueOf(max)
            ));
        } else {
            playSound(player, config.ui().sounds().getFail());
            messages.send(player, "use_fail_no_change");
        }
    }

    public ItemStack createItem(EnergyItemType type, int amount, boolean withNbt) {
        EnergyConfig.EnergyItemDefinition definition = type == EnergyItemType.SHINY ? config.items().getShiny() : config.items().getFaded();
        Material material = definition.getMaterial() == null ? Material.PAPER : definition.getMaterial();
        ItemStack stack = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (definition.getDisplayName() != null && !definition.getDisplayName().isEmpty()) {
                meta.displayName(LEGACY.deserialize(definition.getDisplayName()));
            }
            if (withNbt) {
                PersistentDataContainer container = meta.getPersistentDataContainer();
                container.set(itemTypeKey, PersistentDataType.STRING, type.name());
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public void giveItem(Player player, EnergyItemType type, int amount, boolean withNbt) {
        ItemStack stack = createItem(type, amount, withNbt);
        Map<Integer, ItemStack> remaining = player.getInventory().addItem(stack);
        if (!remaining.isEmpty()) {
            remaining.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        }
    }

    public EnergyItemType identify(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        if (config.items().isRequireNbt()) {
            PersistentDataContainer container = meta.getPersistentDataContainer();
            String value = container.get(itemTypeKey, PersistentDataType.STRING);
            if (value == null) {
                return null;
            }
            try {
                return EnergyItemType.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        Material expectedShiny = config.items().getShiny().getMaterial();
        Material expectedFaded = config.items().getFaded().getMaterial();
        if (stack.getType() != (expectedShiny == null ? Material.PAPER : expectedShiny)
                && stack.getType() != (expectedFaded == null ? Material.PAPER : expectedFaded)) {
            return null;
        }
        String name = getDisplayName(meta);
        if (name == null) {
            return null;
        }
        String shinyName = normalise(config.items().getShiny().getDisplayName());
        String fadedName = normalise(config.items().getFaded().getDisplayName());
        String normalizedName = normalise(name);
        if (Objects.equals(normalizedName, shinyName)) {
            return EnergyItemType.SHINY;
        }
        if (Objects.equals(normalizedName, fadedName)) {
            return EnergyItemType.FADED;
        }
        return null;
    }

    private String getDisplayName(ItemMeta meta) {
        if (!meta.hasDisplayName()) {
            return null;
        }
        return LEGACY.serialize(meta.displayName());
    }

    private String normalise(String input) {
        if (input == null) {
            return "";
        }
        String serialized = LEGACY.serialize(LEGACY.deserialize(input));
        if (config.items().isAllowDisplayNameColorCodes()) {
            return serialized.trim();
        }
        String stripped = ChatColor.stripColor(serialized);
        return stripped == null ? "" : stripped.trim().toLowerCase(Locale.ROOT);
    }

    private void playSound(Player player, String name) {
        if (name == null || name.isEmpty()) {
            return;
        }
        try {
            Sound sound = Sound.sound(Key.key(name.toLowerCase(Locale.ROOT)), Sound.Source.PLAYER, 1f, 1f);
            player.playSound(sound);
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Invalid sound key in config: " + name);
        }
    }
}
