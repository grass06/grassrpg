package dev.minigame.rpg.visual;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * The single source of truth for the resource pack's {@code custom_model_data} ids, mirroring the
 * registry in {@code docs/superpowers/specs/2026-12-13-rpg-resource-pack-spec.md} and the generated
 * {@code resourcepack/assets/minecraft/items/paper.json}. All custom visuals ride on a
 * {@link Material#PAPER} carrier whose model dispatches on these ids, so {@link #paper(int)} is how
 * the plugin produces any custom-looking item or display-entity rig.
 */
public final class PackTextures {

    // Currency
    public static final int COIN_COPPER = 1000;
    public static final int COIN_SILVER = 1001;
    public static final int COIN_GOLD = 1002;
    public static final int COIN_PLATINUM = 1003;
    public static final int PURSE = 1004;

    // Job badges
    public static final int JOB_BAKER = 1100;
    public static final int JOB_COOK = 1101;
    public static final int JOB_BLACKSMITH = 1102;
    public static final int JOB_ADVENTURER = 1103;

    // GUI widgets
    public static final int BTN_CRAFT = 1200;
    public static final int BTN_CONFIRM = 1201;
    public static final int BTN_CANCEL = 1202;
    public static final int BTN_BUY = 1203;
    public static final int BTN_SELL = 1204;
    public static final int ARROW_RIGHT = 1205;
    public static final int SLOT_LOCKED = 1206;
    public static final int QUALITY_STAR_ON = 1207;
    public static final int QUALITY_STAR_OFF = 1208;
    public static final int METER_FILL = 1209;
    public static final int METER_EMPTY = 1210;

    // NPC appearances
    public static final int NPC_VILLAGER_MAN = 2000;
    public static final int NPC_VILLAGER_WOMAN = 2001;
    public static final int NPC_CHILD = 2002;
    public static final int NPC_BAKER = 2003;
    public static final int NPC_COOK = 2004;
    public static final int NPC_BLACKSMITH = 2005;
    public static final int NPC_MERCHANT = 2006;
    public static final int NPC_GUARD = 2007;
    public static final int NPC_KING = 2008;

    // Enemies / allies / training
    public static final int ENEMY_BANDIT = 2100;
    public static final int ENEMY_BRUTE = 2101;
    public static final int ENEMY_WOLF = 2102;
    public static final int ALLY_SOLDIER = 2103;
    public static final int COMBAT_DUMMY = 2110;

    // Heraldry & titles
    public static final int BANNER_KINGDOM_GENERIC = 3000;
    public static final int TITLE_FIRST_KING = 3001;
    public static final int CREST_WAR = 3002;
    public static final int CREST_PEACE = 3003;

    private PackTextures() {
    }

    /** A {@code paper} item carrying the given custom_model_data, so the pack renders it as that art. */
    public static ItemStack paper(int customModelData) {
        ItemStack stack = new ItemStack(Material.PAPER);
        ItemMeta meta = stack.getItemMeta();
        meta.setCustomModelData(customModelData);
        stack.setItemMeta(meta);
        return stack;
    }
}
