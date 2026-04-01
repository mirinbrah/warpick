package player.warpickaxe;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class WarPickaxe extends JavaPlugin implements Listener {

    private NamespacedKey key;
    private final Set<UUID> isBreaking = new HashSet<>();

    @Override
    public void onEnable() {
        this.key = new NamespacedKey(this, "war_pickaxe");
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (!player.hasPermission("warpickaxe.give")) return true;

        ItemStack pickaxe = new ItemStack(Material.NETHERITE_PICKAXE);
        ItemMeta meta = pickaxe.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("Кирка Войны", NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD));
            meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            pickaxe.setItemMeta(meta);
        }

        Enchantment sharpness = Registry.ENCHANTMENT.get(NamespacedKey.minecraft("sharpness"));
        Enchantment efficiency = Registry.ENCHANTMENT.get(NamespacedKey.minecraft("efficiency"));

        if (sharpness != null) pickaxe.addUnsafeEnchantment(sharpness, 10);
        if (efficiency != null) pickaxe.addUnsafeEnchantment(efficiency, 5);

        player.getInventory().addItem(pickaxe);
        return true;
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (isBreaking.contains(p.getUniqueId())) return;

        ItemStack item = p.getInventory().getItemInMainHand();
        if (item.getType() != Material.NETHERITE_PICKAXE || item.getItemMeta() == null) return;
        if (!item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) return;

        RayTraceResult ray = p.rayTraceBlocks(6);
        if (ray == null || ray.getHitBlockFace() == null) return;

        BlockFace face = ray.getHitBlockFace();
        Block center = e.getBlock();

        int dx = 0, dy = 0, dz = 0;
        switch (face) {
            case UP, DOWN -> { dx = 1; dz = 1; }
            case NORTH, SOUTH -> { dx = 1; dy = 1; }
            case EAST, WEST -> { dz = 1; dy = 1; }
            default -> {}
        }

        isBreaking.add(p.getUniqueId());
        try {
            for (int x = -dx; x <= dx; x++) {
                for (int y = -dy; y <= dy; y++) {
                    for (int z = -dz; z <= dz; z++) {
                        Block b = center.getRelative(x, y, z);
                        if (!b.equals(center) && b.getType() != Material.BEDROCK && !b.getType().isAir()) {
                            p.breakBlock(b);
                        }
                    }
                }
            }
        } finally {
            isBreaking.remove(p.getUniqueId());
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (!(e.getEntity() instanceof Player victim)) return;

        ItemStack item = p.getInventory().getItemInMainHand();
        if (item.getType() != Material.NETHERITE_PICKAXE || item.getItemMeta() == null) return;
        if (!item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) return;

        if (Math.random() < 0.3) {
            boolean damagedArmor = false;
            ItemStack[] armor = victim.getInventory().getArmorContents();

            for (int i = 0; i < armor.length; i++) {
                ItemStack piece = armor[i];
                if (piece == null || piece.getType().isAir() || !piece.hasItemMeta()) continue;

                if (piece.getItemMeta() instanceof Damageable dmg) {
                    int maxDurability = piece.getType().getMaxDurability();
                    if (maxDurability > 0) {
                        int currentDamage = dmg.getDamage();
                        int newDamage = currentDamage + 60;

                        if (newDamage >= maxDurability) {
                            newDamage = maxDurability - 1;
                        }

                        dmg.setDamage(newDamage);
                        piece.setItemMeta(dmg);
                        armor[i] = piece;
                        damagedArmor = true;
                    }
                }
            }

            if (damagedArmor) {
                victim.getInventory().setArmorContents(armor);
                p.playSound(p.getLocation(), Sound.ITEM_SHIELD_BREAK, 1.0f, 0.5f);
                victim.playSound(victim.getLocation(), Sound.ITEM_SHIELD_BREAK, 1.0f, 0.5f);
            }
        }
    }
}