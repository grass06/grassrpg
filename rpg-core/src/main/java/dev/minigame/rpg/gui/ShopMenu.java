package dev.minigame.rpg.gui;

import dev.minigame.rpg.carriage.CarriageItem;
import dev.minigame.rpg.economy.Goods;
import dev.minigame.rpg.economy.InsufficientFundsException;
import dev.minigame.rpg.economy.Market;
import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.economy.TradeService;
import dev.minigame.rpg.economy.TradeTerms;
import dev.minigame.rpg.npc.Mannequins;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.visual.PackTextures;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The market screen: every {@link Goods} entry is shown with its live buy and sell price from the
 * shared {@link Market}. Left-click buys one (shift: a stack of 8), right-click sells one (shift: 8)
 * from the player's inventory, or however many are worth a copper. The stall only stocks the catalog, but it buys anything: clicking an
 * item in the player's own inventory sells it. Prices walk with each unit traded and drift back over time, and the
 * shop's sell spread means buying to sell straight back always loses coin. The title is the pack's
 * shop glyph so the resource pack can draw a market-stall background.
 */
public final class ShopMenu implements RpgMenu {

    private static final int[] GOOD_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43};
    private static final int PREV_SLOT = 45;
    private static final int STABLE_SLOT = 47;
    private static final int PURSE_SLOT = 49;
    private static final int NEXT_SLOT = 53;
    private static final int BULK = 8;

    private final PlayerProfile profile;
    private final Market market;
    private final Inventory inventory;
    private final Map<Integer, Goods.Good> slotToGood = new HashMap<>();
    private final List<Goods.Good> goods = Goods.all();
    private final Shops shops;
    private Player viewer;
    private int page;
    /** The deal on offer, re-read from the player's standing on every refresh. */
    private TradeTerms terms = TradeTerms.STANDARD;

    ShopMenu(PlayerProfile profile, Market market, String shopName, Shops shops) {
        this.profile = profile;
        this.market = market;
        this.shops = shops;
        this.inventory = Bukkit.createInventory(this, 54, GuiFont.plain(profile.playerId()) ? Component.text("Shop") : GuiFont.shopTitle());
    }

    public void open(Player player) {
        this.viewer = player;
        populate();
        player.openInventory(inventory);
    }

    private void populate() {
        inventory.clear();
        slotToGood.clear();
        if (viewer != null) {
            terms = shops.terms(viewer).orElse(TradeTerms.STANDARD);
        }
        int first = page * GOOD_SLOTS.length;
        for (int i = 0; i < GOOD_SLOTS.length && first + i < goods.size(); i++) {
            Goods.Good good = goods.get(first + i);
            Material mat = Material.matchMaterial(good.itemId());
            if (mat == null) {
                continue;
            }
            inventory.setItem(GOOD_SLOTS[i], icon(good, mat));
            slotToGood.put(GOOD_SLOTS[i], good);
        }
        inventory.setItem(PURSE_SLOT, purseIcon());
        inventory.setItem(STABLE_SLOT, button(Mannequins.model("grassrpg:carriage/cart"), "Carriages"));
        if (page > 0) {
            inventory.setItem(PREV_SLOT, button(new ItemStack(Material.ARROW), "Previous page"));
        }
        if (page < pageCount() - 1) {
            inventory.setItem(NEXT_SLOT, button(PackTextures.paper(PackTextures.ARROW_RIGHT), "Next page"));
        }
    }

    private int pageCount() {
        return Math.max(1, (goods.size() + GOOD_SLOTS.length - 1) / GOOD_SLOTS.length);
    }

    private static ItemStack button(ItemStack stack, String label) {
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(line(label, NamedTextColor.YELLOW));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack icon(Goods.Good good, Material mat) {
        ItemStack icon = new ItemStack(mat);
        ItemMeta meta = icon.getItemMeta();
        meta.displayName(line(good.displayName(), NamedTextColor.GOLD));
        double mult = market.multiplier(good.itemId());
        String trend = mult > 1.02 ? "▲ in demand" : mult < 0.98 ? "▼ glutted" : "● steady";
        NamedTextColor trendColor = mult > 1.02 ? NamedTextColor.RED : mult < 0.98 ? NamedTextColor.GREEN
                : NamedTextColor.GRAY;
        List<Component> lore = new ArrayList<>();
        lore.add(line("Buy:  " + TradeService.quoteBuy(market, good.itemId(), 1, terms), NamedTextColor.YELLOW));
        lore.add(line("Sell: " + TradeService.quoteSell(market, good.itemId(), 1, terms), NamedTextColor.AQUA));
        lore.add(line(trend, trendColor));
        int owned = viewer == null ? 0 : count(viewer.getInventory(), mat);
        lore.add(line("You have " + owned, NamedTextColor.GRAY));
        lore.add(Component.empty());
        lore.add(line("Left-click: buy 1  (shift: " + BULK + ")", NamedTextColor.DARK_GRAY));
        int least = owned == 0 ? 1 : TradeService.smallestSale(market, good.itemId(), owned, terms, 1.0);
        lore.add(line("Right-click: sell " + least + "  (shift: " + Math.max(least, BULK) + ")", NamedTextColor.DARK_GRAY));
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack purseIcon() {
        ItemStack purse = PackTextures.paper(PackTextures.PURSE);
        ItemMeta meta = purse.getItemMeta();
        meta.displayName(line("Purse: " + profile.purse().balance(), NamedTextColor.GOLD));
        if (viewer != null) {
            int discount = 100 - terms.buyPercent();
            String deal = discount > 0 ? discount + "% off purchases"
                    : discount < 0 ? (-discount) + "% markup" : "standard prices";
            meta.lore(List.of(
                    line("Standing: " + Shops.pretty(shops.tier(viewer)) + " (" + deal + ")", NamedTextColor.GRAY),
                    line("Trading here earns the merchants' goodwill.", NamedTextColor.DARK_GRAY),
                    Component.empty(),
                    line("The merchant buys anything! In your inventory:", NamedTextColor.YELLOW),
                    line("Left-click: sell 1 (cheap things by the handful)", NamedTextColor.GRAY),
                    line("Shift-click: sell the whole stack", NamedTextColor.GRAY),
                    line("Right-click: ask the price", NamedTextColor.GRAY)));
        }
        purse.setItemMeta(meta);
        return purse;
    }

    @Override
    public void handleClick(int rawSlot, ClickType click, Player player) {
        if (shops.terms(player).isEmpty()) {
            player.closeInventory(); // standing collapsed while browsing
            player.sendRichMessage("<red>The merchant has stopped dealing with you.");
            return;
        }
        terms = shops.terms(player).get();
        if (rawSlot == PREV_SLOT && page > 0) {
            page--;
            populate();
            return;
        }
        if (rawSlot == NEXT_SLOT && page < pageCount() - 1) {
            page++;
            populate();
            return;
        }
        if (rawSlot == STABLE_SLOT) {
            player.openInventory(new StableMenu(profile).getInventory());
            return;
        }
        Goods.Good good = slotToGood.get(rawSlot);
        if (good == null) {
            return;
        }
        Material mat = Material.matchMaterial(good.itemId());
        if (mat == null) {
            return;
        }
        switch (click) {
            case LEFT -> buy(player, good, mat, 1);
            case SHIFT_LEFT -> buy(player, good, mat, BULK);
            case RIGHT -> sell(player, good, mat, 1);
            case SHIFT_RIGHT -> sell(player, good, mat, BULK);
            default -> {
                return;
            }
        }
        populate();
    }

    private void buy(Player player, Goods.Good good, Material mat, int quantity) {
        Money cost;
        try {
            cost = TradeService.buy(profile.purse(), market, good.itemId(), quantity, terms).amount();
        } catch (InsufficientFundsException e) {
            player.sendRichMessage("<red>You can't afford " + quantity + "x " + good.displayName()
                    + " (<yellow>" + TradeService.quoteBuy(market, good.itemId(), quantity, terms) + "<red>).");
            return;
        }
        // Anything that doesn't fit is dropped at the player's feet rather than lost.
        player.getInventory().addItem(new ItemStack(mat, quantity)).values()
                .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        player.sendRichMessage("<green>Bought <white>" + quantity + "x " + good.displayName()
                + "<green> for <yellow>" + cost + "<green>.");
        shops.recordTrade(player, cost);
    }

    private void sell(Player player, Goods.Good good, Material mat, int requested) {
        PlayerInventory inv = player.getInventory();
        int owned = count(inv, mat);
        if (owned <= 0) {
            player.sendRichMessage("<red>You have no " + good.displayName() + " to sell.");
            return;
        }
        int quantity = Math.min(owned, Math.max(requested, TradeService.smallestSale(market, good.itemId(), owned, terms, 1.0)));
        inv.removeItem(new ItemStack(mat, quantity));
        Money payout = TradeService.sell(profile.purse(), market, good.itemId(), quantity, terms).amount();
        player.sendRichMessage("<green>Sold <white>" + quantity + "x " + good.displayName()
                + "<green> for <yellow>" + payout + "<green>.");
        shops.recordTrade(player, payout);
    }

    /** Sells (or, on right-click, prices) whatever is in {@code slot} of the player's inventory. */
    @Override
    public void handleOwnInventoryClick(int slot, ClickType click, Player player) {
        boolean ask = click == ClickType.RIGHT;
        boolean all = click == ClickType.SHIFT_LEFT;
        if (!ask && !all && click != ClickType.LEFT) {
            return;
        }
        TradeTerms deal = shops.terms(player).orElse(null);
        if (deal == null) {
            player.closeInventory();
            player.sendRichMessage("<red>The merchant has stopped dealing with you.");
            return;
        }
        terms = deal;
        ItemStack stack = player.getInventory().getItem(slot);
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (dev.minigame.rpg.season.FestivalItems.festive(stack)) {
            player.sendRichMessage("<gray>Merchants don't take festival things. Spend tokens with <white>/event</white>.");
            return;
        }
        String id = stack.getType().getKey().toString();
        if (!market.has(id)) {
            return; // every real item is registered at startup
        }
        Component name = Component.translatable(stack.getType().translationKey(), NamedTextColor.WHITE);
        double condition = condition(stack);
        int least = TradeService.smallestSale(market, id, count(player.getInventory(), stack), terms, condition);
        if (ask) {
            Component price = Component.text("The merchant offers ", NamedTextColor.GRAY)
                    .append(money(TradeService.quoteSell(market, id, least, terms, condition)))
                    .append(Component.text(" for " + least + "x ")).append(name);
            if (stack.getAmount() > least) {
                price = price.append(Component.text(", or "))
                        .append(money(TradeService.quoteSell(market, id, stack.getAmount(), terms, condition)))
                        .append(Component.text(" for all " + stack.getAmount()));
            }
            player.sendMessage(price.append(Component.text(".")));
            return;
        }
        if (CarriageItem.in(stack) != null) {
            player.sendMessage(Component.text("The merchant doesn't buy carriages back.", NamedTextColor.RED));
            return;
        }
        if (holdsItems(stack)) {
            player.sendMessage(Component.text("Empty the ", NamedTextColor.RED).append(name)
                    .append(Component.text(" first, or you'd lose what's inside.")));
            return;
        }
        if (!all && isSpecial(stack)) {
            player.sendMessage(Component.text("That ", NamedTextColor.YELLOW).append(name)
                    .append(Component.text(" is enchanted or customised, and the merchant only pays the plain price. "
                            + "Shift-click to sell it anyway.")));
            return;
        }
        // The clicked stack goes first; cheap things are made up to a copper's worth from the rest.
        ItemStack kind = stack.clone();
        int quantity = Math.max(least, all ? stack.getAmount() : 1);
        if (quantity >= stack.getAmount()) {
            player.getInventory().setItem(slot, null);
        } else {
            ItemStack rest = stack.clone();
            rest.setAmount(stack.getAmount() - quantity);
            player.getInventory().setItem(slot, rest);
        }
        if (quantity > kind.getAmount()) {
            player.getInventory().removeItem(kind.asQuantity(quantity - kind.getAmount()));
        }
        Money payout = TradeService.sell(profile.purse(), market, id, quantity, terms, condition).amount();
        player.sendMessage(Component.text("Sold ", NamedTextColor.GREEN)
                .append(Component.text(quantity + "x ", NamedTextColor.WHITE)).append(name)
                .append(Component.text(" for ")).append(money(payout)).append(Component.text(".")));
        shops.recordTrade(player, payout);
        populate();
    }

    private static Component money(Money amount) {
        return Component.text(amount.toString(), NamedTextColor.YELLOW);
    }

    /** How much life a tool or armour piece has left, 0..1; things that don't wear out are 1. */
    private static double condition(ItemStack stack) {
        Integer max = stack.getData(DataComponentTypes.MAX_DAMAGE);
        Integer damage = stack.getData(DataComponentTypes.DAMAGE);
        if (max == null || damage == null || max <= 0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, 1.0 - (double) damage / max));
    }

    /** True for a shulker box, bundle or the like with something in it. */
    private static boolean holdsItems(ItemStack stack) {
        var container = stack.getData(DataComponentTypes.CONTAINER);
        var bundle = stack.getData(DataComponentTypes.BUNDLE_CONTENTS);
        return container != null && container.contents().stream().anyMatch(i -> !i.isEmpty())
                || bundle != null && !bundle.contents().isEmpty();
    }

    /** True if the item is more than a plain (possibly worn) one: enchanted, renamed, written in... */
    private static boolean isSpecial(ItemStack stack) {
        ItemStack unworn = stack.clone();
        unworn.resetData(DataComponentTypes.DAMAGE);
        return !unworn.isSimilar(new ItemStack(stack.getType()));
    }

    /** Plain (un-renamed, un-enchanted) stacks of {@code mat}: what the stall's own buttons sell. */
    private static int count(PlayerInventory inv, Material mat) {
        return count(inv, new ItemStack(mat));
    }

    /** How many items just like {@code kind} there are. */
    private static int count(PlayerInventory inv, ItemStack kind) {
        int n = 0;
        for (ItemStack stack : inv.getStorageContents()) {
            if (stack != null && stack.isSimilar(kind)) {
                n += stack.getAmount();
            }
        }
        return n;
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text).color(color).decoration(TextDecoration.ITALIC, false);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
