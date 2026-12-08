package io.github.bakedlibs.dough.items;

import java.lang.reflect.Method;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import io.github.bakedlibs.dough.items.nms.ItemNameAdapter;

/**
 * A utility class providing some methods to handle {@link ItemStack}s.
 * 
 * @author TheBusyBiscuit
 *
 */
public final class ItemUtils {

    private static final ItemNameAdapter adapter = ItemNameAdapter.get();

    /**
     * @implNote {@code org.bukkit.inventory.meta.Damageable} is 1.13+; 1.8 to 1.12 store the damage, and every
     *           other data value, on the {@link ItemStack} itself. The type is only reached reflectively, so this
     *           class loads and runs on every version.
     */
    private static final Class<?> DAMAGEABLE = findClass("org.bukkit.inventory.meta.Damageable");
    private static final Method GET_DAMAGE = findMethod(DAMAGEABLE, "getDamage");
    private static final Method SET_DAMAGE = findMethod(DAMAGEABLE, "setDamage", int.class);
    private static final boolean CUSTOM_MODEL_DATA = findMethod(ItemMeta.class, "hasCustomModelData") != null;
    private static final boolean REGISTRY = findClass("org.bukkit.Registry") != null;

    private ItemUtils() {}

    /**
     * This method returns a human-readable version of this item's name.
     * If the specified {@link ItemStack} has a Custom Display Name, it will return that.
     * Otherwise it will return the english name of it's {@link Material}
     * 
     * @param item
     *            The Item to format
     * 
     * @return The formatted Item Name
     */
    public static @Nonnull String getItemName(@Nullable ItemStack item) {
        if (item == null) {
            return "null";
        } else if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta.hasDisplayName()) {
                return meta.getDisplayName();
            }
        }

        if (adapter != null) {
            try {
                return adapter.getName(item);
            } catch (Exception e) {
                e.printStackTrace();
                return "ERROR";
            }
        } else {
            return "unknown";
        }
    }

    /**
     * This method compares two instances of {@link ItemStack} and checks
     * whether their {@link Material} and {@link ItemMeta} match.
     * 
     * @param a
     *            {@link ItemStack} One
     * @param b
     *            {@link ItemStack} Two
     * @return Whether the two instances of {@link ItemStack} are similiar and can be stacked.
     */
    public static boolean canStack(@Nullable ItemStack a, @Nullable ItemStack b) {
        if (a == null || b == null) {
            return false;
        }

        if (a.getType() != b.getType() || a.hasItemMeta() != b.hasItemMeta()) {
            return false;
        }

        if (!hasDamageableMeta() && a.getDurability() != b.getDurability()) {
            return false;
        }

        if (a.hasItemMeta()) {
            ItemMeta aMeta = a.getItemMeta();
            ItemMeta bMeta = b.getItemMeta();

            // Item Damage
            if (isDamageable(aMeta) != isDamageable(bMeta)) {
                return false;
            }

            if (isDamageable(aMeta) && getDamage(aMeta) != getDamage(bMeta)) {
                return false;
            }

            // Leather Armor Color
            if (aMeta instanceof LeatherArmorMeta != bMeta instanceof LeatherArmorMeta) {
                return false;
            }

            if (aMeta instanceof LeatherArmorMeta && !((LeatherArmorMeta) aMeta).getColor().equals(((LeatherArmorMeta) bMeta).getColor())) {
                return false;
            }

            // Custom Model Data
            if (CUSTOM_MODEL_DATA && !hasSameCustomModelData(aMeta, bMeta)) {
                return false;
            }

            // Enchantments
            if (!aMeta.getEnchants().equals(bMeta.getEnchants())) {
                return false;
            }

            // Display Name
            if (aMeta.hasDisplayName() != bMeta.hasDisplayName()) {
                return false;
            }

            if (aMeta.hasDisplayName() && !aMeta.getDisplayName().equals(bMeta.getDisplayName())) {
                return false;
            }

            // Lore
            if (aMeta.hasLore() != bMeta.hasLore()) {
                return false;
            }

            if (aMeta.hasLore()) {
                List<String> aLore = aMeta.getLore();
                List<String> bLore = bMeta.getLore();

                if (aLore.size() != bLore.size()) {
                    return false;
                }

                for (int i = 0; i < aLore.size(); i++) {
                    if (!aLore.get(i).equals(bLore.get(i))) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    /**
     * This method damages the specified Item by 1.
     * If ignoredEnchantments is set to false, it will factor in the "Unbreaking" Enchantment.
     * 
     * @param item
     *            The Item to damage
     * @param ignoreEnchantments
     *            Whether the Unbreaking Enchantment should be ignored
     */
    public static void damageItem(@Nonnull ItemStack item, boolean ignoreEnchantments) {
        damageItem(item, 1, ignoreEnchantments);
    }

    /**
     * This method damages the specified Item by the given amount.
     * If ignoredEnchantments is set to false, it will factor in the "Unbreaking" Enchantment.
     * 
     * @param item
     *            The Item to damage
     * @param damage
     *            The amount of damage to apply
     * @param ignoreEnchantments
     *            Whether the Unbreaking Enchantment should be ignored
     */
    public static void damageItem(@Nonnull ItemStack item, int damage, boolean ignoreEnchantments) {
        if (item.getType() != Material.AIR && item.getAmount() > 0) {
            int remove = damage;

            Enchantment unbreaking = ignoreEnchantments ? null : findUnbreaking();

            if (unbreaking != null && item.getEnchantments().containsKey(unbreaking)) {
                int level = item.getEnchantmentLevel(unbreaking);

                for (int i = 0; i < damage; i++) {
                    if (Math.random() * 100 <= (60 + Math.floorDiv(40, (level + 1)))) {
                        remove--;
                    }
                }
            }

            if (!hasDamageableMeta()) {
                int newDamage = item.getDurability() + remove;

                if (newDamage > item.getType().getMaxDurability()) {
                    item.setAmount(0);
                } else {
                    item.setDurability((short) newDamage);
                }

                return;
            }

            ItemMeta meta = item.getItemMeta();
            int newDamage = getDamage(meta) + remove;

            if (newDamage > item.getType().getMaxDurability()) {
                item.setAmount(0);
            } else {
                setDamage(meta, newDamage);
                item.setItemMeta(meta);
            }
        }
    }

    /**
     * This Method will consume the Item in the specified slot.
     * See {@link ItemUtils#consumeItem(ItemStack, int, boolean)} for further details.
     * 
     * @param item
     *            The Item to consume
     * @param replaceConsumables
     *            Whether Consumable Items should be replaced with their "empty" version, see
     *            {@link ItemUtils#consumeItem(ItemStack, int, boolean)}
     */
    public static void consumeItem(@Nonnull ItemStack item, boolean replaceConsumables) {
        consumeItem(item, 1, replaceConsumables);
    }

    /**
     * This Method consumes a specified amount of items from the
     * specified slot.
     * 
     * The items will be removed from the slot, if the slot does not hold enough items,
     * it will be replaced with null.
     * Note that this does not check whether there are enough Items present,
     * if you specify a bigger amount than present, it will simply set the Item to null.
     * 
     * If replaceConsumables is true, the following things will not be replaced with 'null':
     * {@code Buckets -> new ItemStack(Material.BUCKET)}
     * {@code Potions -> new ItemStack(Material.GLASS_BOTTLE)}
     * 
     * @param item
     *            The Item to consume
     * @param amount
     *            How many Items should be removed
     * @param replaceConsumables
     *            Whether Items should be replaced with their "empty" version
     */
    public static void consumeItem(@Nonnull ItemStack item, int amount, boolean replaceConsumables) {
        if (item.getType() != Material.AIR && item.getAmount() > 0) {
            if (replaceConsumables) {
                switch (item.getType()) {
                    case POTION:
                    case DRAGON_BREATH:
                    case HONEY_BOTTLE:
                        replaceWithEmpty(item, Material.GLASS_BOTTLE);
                        return;
                    case WATER_BUCKET:
                    case LAVA_BUCKET:
                    case MILK_BUCKET:
                        replaceWithEmpty(item, Material.BUCKET);
                        return;
                    default:
                        break;
                }
            }

            if (item.getAmount() <= amount) {
                item.setAmount(0);
            } else {
                item.setAmount(item.getAmount() - amount);
            }
        }
    }

    /**
     * Turns a consumed bottle or bucket into its plain empty form.
     *
     * @implNote {@code setType} keeps the item's meta, so without clearing it the empty bottle would still carry the
     *           consumed item's name, lore and plugin data, a Slimefun id included.
     */
    private static void replaceWithEmpty(@Nonnull ItemStack item, @Nonnull Material empty) {
        item.setType(empty);
        item.setItemMeta(null);
        item.setAmount(1);
    }

    private static boolean hasDamageableMeta() {
        return GET_DAMAGE != null && SET_DAMAGE != null;
    }

    private static boolean isDamageable(@Nullable ItemMeta meta) {
        return hasDamageableMeta() && DAMAGEABLE.isInstance(meta);
    }

    private static int getDamage(@Nonnull ItemMeta meta) {
        try {
            return (int) GET_DAMAGE.invoke(meta);
        } catch (ReflectiveOperationException x) {
            throw new IllegalStateException("Could not read the damage of " + meta, x);
        }
    }

    private static void setDamage(@Nonnull ItemMeta meta, int damage) {
        try {
            SET_DAMAGE.invoke(meta, damage);
        } catch (ReflectiveOperationException x) {
            throw new IllegalStateException("Could not set the damage of " + meta, x);
        }
    }

    private static boolean hasSameCustomModelData(@Nonnull ItemMeta a, @Nonnull ItemMeta b) {
        if (a.hasCustomModelData() != b.hasCustomModelData()) {
            return false;
        }

        return !a.hasCustomModelData() || a.getCustomModelData() == b.getCustomModelData();
    }

    /**
     * @implNote {@link Registry} is 1.14+ and {@link NamespacedKey} 1.12+; older servers only know the enchantment
     *           by its legacy Bukkit name.
     */
    @SuppressWarnings("deprecation")
    private static @Nullable Enchantment findUnbreaking() {
        if (REGISTRY) {
            return Registry.ENCHANTMENT.get(NamespacedKey.minecraft("unbreaking"));
        }

        return Enchantment.getByName("DURABILITY");
    }

    /**
     * @implNote Loads without initializing: {@link Registry}'s initializer needs a running server, and this runs
     *           in this class's own initializer.
     */
    private static @Nullable Class<?> findClass(@Nonnull String name) {
        try {
            return Class.forName(name, false, ItemUtils.class.getClassLoader());
        } catch (ClassNotFoundException x) {
            return null;
        }
    }

    private static @Nullable Method findMethod(@Nullable Class<?> owner, @Nonnull String name, Class<?>... parameterTypes) {
        if (owner == null) {
            return null;
        }

        try {
            return owner.getMethod(name, parameterTypes);
        } catch (NoSuchMethodException x) {
            return null;
        }
    }

}
