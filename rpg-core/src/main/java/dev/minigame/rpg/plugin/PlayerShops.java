package dev.minigame.rpg.plugin;

import dev.minigame.rpg.economy.Money;
import dev.minigame.rpg.economy.Purse;
import dev.minigame.rpg.kingdom.ChunkPos;
import dev.minigame.rpg.kingdom.ClaimMap;
import dev.minigame.rpg.kingdom.Kingdom;
import dev.minigame.rpg.kingdom.KingdomService;
import dev.minigame.rpg.profile.PlayerProfile;
import dev.minigame.rpg.profile.ProfileService;
import dev.minigame.rpg.shop.ShopOffer;
import dev.minigame.rpg.shop.ShopRecord;
import dev.minigame.rpg.shop.Tills;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.HangingSign;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shops that players run. A sign reading {@code [shop]} (or {@code [buy]}) over a price, put on a chest or
 * barrel, makes it a shop dealing in whatever is in it at the time. From then on only the owner opens the
 * chest; anyone else who clicks it or the sign gets {@link PlayerShopMenu}. Takings go into the owner's
 * till (shared by all their shops), which also pays for buying shops; {@code /shop} moves coins between
 * till and purse and finds shops nearby. Every sale gives {@link ShopOffer#FEE_PERCENT}% to the kingdom
 * whose land the shop stands on, or to no one in the wild. Shops can't be broken, burnt, blown up, pushed
 * or drained by hoppers, whatever land they're on.
 */
public final class PlayerShops implements Listener, TabExecutor {

    static final int MAX_SHOPS = 30;
    /** How near the sign a customer has to stand. */
    private static final double REACH = 8;
    private static final int FOUND = 8;

    record Key(String world, int x, int y, int z) {
        static Key of(Block b) {
            return new Key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        }

        Key offset(int dx, int dz) {
            return new Key(world, x + dx, y, z + dz);
        }
    }

    /** One shop. Only how much is in stock changes; a new price means a new sign. */
    static final class Shop {
        final Key sign;
        final Key chest;
        final UUID owner;
        final ShopOffer offer;
        final ItemStack kind;
        final byte[] kindBytes;
        volatile int stock;

        Shop(Key sign, Key chest, UUID owner, ShopOffer offer, ItemStack kind, byte[] kindBytes, int stock) {
            this.sign = sign;
            this.chest = chest;
            this.owner = owner;
            this.offer = offer;
            this.kind = kind;
            this.kindBytes = kindBytes;
            this.stock = stock;
        }

        boolean selling() {
            return offer.mode() == ShopOffer.Mode.SELL;
        }
    }

    private final Plugin plugin;
    private final ProfileService profiles;
    private final KingdomService kingdoms;
    private final ClaimMap claims;
    private final Tills tills = new Tills();
    private final Map<Key, Shop> bySign = new ConcurrentHashMap<>();
    private final Map<Key, Shop> byChest = new ConcurrentHashMap<>();

    PlayerShops(Plugin plugin, ProfileService profiles, KingdomService kingdoms, ClaimMap claims) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.kingdoms = kingdoms;
        this.claims = claims;
    }

    // ---------------------------------------------------------------- saving

    void restore(List<ShopRecord> saved, Map<UUID, Long> savedTills) {
        tills.restore(savedTills);
        for (ShopRecord r : saved) {
            try {
                ItemStack kind = ItemStack.deserializeBytes(r.kind());
                ShopOffer offer = new ShopOffer(r.mode(), r.lot(), Money.ofCopper(r.price()));
                add(new Shop(new Key(r.world(), r.signX(), r.signY(), r.signZ()),
                        new Key(r.world(), r.chestX(), r.chestY(), r.chestZ()), r.owner(), offer, kind, r.kind(), r.stock()));
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Dropped a player shop at " + r.signX() + "," + r.signY() + "," + r.signZ()
                        + " that could not be read: " + e.getMessage());
            }
        }
    }

    List<ShopRecord> records() {
        List<ShopRecord> out = new ArrayList<>();
        for (Shop s : bySign.values()) {
            out.add(new ShopRecord(s.sign.world(), s.sign.x(), s.sign.y(), s.sign.z(), s.chest.x(), s.chest.y(), s.chest.z(),
                    s.owner, s.offer.mode(), s.offer.lot(), s.offer.price().copper(), s.kindBytes, s.stock));
        }
        return out;
    }

    Map<UUID, Long> tills() {
        return tills.snapshot();
    }

    int count() {
        return bySign.size();
    }

    private void add(Shop s) {
        bySign.put(s.sign, s);
        byChest.put(s.chest, s);
    }

    private void remove(Shop s) {
        bySign.remove(s.sign, s);
        byChest.remove(s.chest, s);
    }

    // ---------------------------------------------------------------- finding shops in the world

    private static Block block(Key k) {
        World w = Bukkit.getWorld(k.world());
        if (w == null || !w.isChunkLoaded(k.x() >> 4, k.z() >> 4)) {
            return null;
        }
        return w.getBlockAt(k.x(), k.y(), k.z());
    }

    private static boolean container(Block b) {
        var state = b.getState(false);
        return state instanceof Chest || state instanceof Barrel;
    }

    /** The shop {@code b} is the sign or chest of (either half of a double chest), if any. */
    Shop at(Block b) {
        if (bySign.isEmpty()) {
            return null;
        }
        Key k = Key.of(b);
        Shop s = bySign.get(k);
        if (s == null) {
            s = byChest.get(k);
        }
        if (s == null && b.getState(false) instanceof Chest chest
                && chest.getInventory().getHolder(false) instanceof DoubleChest pair) {
            s = shopOf(pair);
        }
        return s != null && standing(s) ? s : null;
    }

    /** True for any block that belongs to a shop: kept from harm without looking deeper. */
    boolean guarded(Block b) {
        if (bySign.isEmpty()) {
            return false;
        }
        Key k = Key.of(b);
        if (bySign.containsKey(k) || byChest.containsKey(k)) {
            return true;
        }
        if (!Tag.ALL_SIGNS.isTagged(b.getType()) && (b.getType() == Material.CHEST || b.getType() == Material.TRAPPED_CHEST
                || b.getType().name().endsWith("COPPER_CHEST"))) {
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (byChest.containsKey(k.offset(d[0], d[1]))) {
                    return true; // the other half of a shop's double chest
                }
            }
        }
        return false;
    }

    private Shop shopOf(DoubleChest pair) {
        for (InventoryHolder half : new InventoryHolder[] {pair.getLeftSide(false), pair.getRightSide(false)}) {
            if (half instanceof Chest c) {
                Shop s = byChest.get(Key.of(c.getBlock()));
                if (s != null) {
                    return s;
                }
            }
        }
        return null;
    }

    private Shop shopOf(Inventory inv) {
        if (bySign.isEmpty()) {
            return null;
        }
        InventoryHolder holder = inv.getHolder(false);
        if (holder instanceof DoubleChest pair) {
            return shopOf(pair);
        }
        if (holder instanceof Container box) {
            return byChest.get(Key.of(box.getBlock()));
        }
        return null;
    }

    /** False, and forgotten, if the sign or chest has gone some way nobody saw (an admin tool, say). */
    private boolean standing(Shop s) {
        Block sign = block(s.sign);
        Block chest = block(s.chest);
        if (sign == null || chest == null) {
            return true; // not loaded: nothing can have happened to it
        }
        if (Tag.ALL_SIGNS.isTagged(sign.getType()) && container(chest)) {
            return true;
        }
        remove(s);
        return false;
    }

    private static Block supportOf(Block sign) {
        BlockData d = sign.getBlockData();
        if (d instanceof WallSign wall) {
            return sign.getRelative(wall.getFacing().getOppositeFace());
        }
        if (d instanceof org.bukkit.block.data.type.Sign) {
            return sign.getRelative(BlockFace.DOWN);
        }
        if (d instanceof HangingSign) {
            return sign.getRelative(BlockFace.UP);
        }
        return null;
    }

    Inventory inventory(Shop s) {
        Block b = block(s.chest);
        return b != null && b.getState(false) instanceof Container box ? box.getInventory() : null;
    }

    // ---------------------------------------------------------------- setting up a shop

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWrite(SignChangeEvent e) {
        if (e.getSide() != Side.FRONT) {
            return;
        }
        ShopOffer.Mode mode = ShopOffer.tag(plain(e.line(0)));
        if (mode == null) {
            return;
        }
        Player p = e.getPlayer();
        Block chestBlock = supportOf(e.getBlock());
        if (chestBlock == null || !container(chestBlock)) {
            refuse(e, p, "Put the shop sign on the side or top of a chest or barrel.");
            return;
        }
        if (at(chestBlock) != null) {
            refuse(e, p, "That chest is a shop already.");
            return;
        }
        if (!p.hasPermission("rpg.admin") && owned(p.getUniqueId()).size() >= MAX_SHOPS) {
            refuse(e, p, "You have " + MAX_SHOPS + " shops already. Break the sign of one you don't need.");
            return;
        }
        ShopOffer offer;
        try {
            offer = ShopOffer.parse(mode, plain(e.line(1)) + " " + plain(e.line(2)) + " " + plain(e.line(3)));
        } catch (IllegalArgumentException bad) {
            refuse(e, p, bad.getMessage());
            return;
        }
        Inventory inv = ((Container) chestBlock.getState(false)).getInventory();
        ItemStack kind = null;
        for (ItemStack item : inv.getContents()) {
            if (item != null && !item.isEmpty()) {
                kind = item.asOne();
                break;
            }
        }
        if (kind == null) {
            refuse(e, p, mode == ShopOffer.Mode.SELL ? "Put what you want to sell in the chest first."
                    : "Put one of what you want to buy in the chest first, so the shop knows what to take.");
            return;
        }
        Shop shop = new Shop(Key.of(e.getBlock()), Key.of(chestBlock), p.getUniqueId(), offer, kind, kind.serializeAsBytes(),
                count(inv, kind));
        add(shop);
        e.line(0, heading(shop, true));
        e.line(1, Component.text(p.getName()));
        e.line(2, Component.text(offer.priceText()));
        e.line(3, kind.effectiveName());
        Block signBlock = e.getBlock();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (signBlock.getState() instanceof Sign sign) {
                sign.setWaxed(true); // nobody rewrites the price behind the owner's back
                sign.update(true, false);
            }
            refresh(shop);
        });
        Component what = kind.effectiveName().colorIfAbsent(NamedTextColor.WHITE);
        if (shop.selling()) {
            p.sendMessage(Component.text("Your shop is open: ", NamedTextColor.GREEN).append(what)
                    .append(Component.text(", " + offer.priceText() + ". Keep the chest stocked; only you can open it. "
                            + "Takings go into your till: ", NamedTextColor.GREEN))
                    .append(Component.text("/shop collect", NamedTextColor.YELLOW)));
        } else {
            p.sendMessage(Component.text("Your shop is buying ", NamedTextColor.GREEN).append(what)
                    .append(Component.text(", " + offer.priceText() + ". It pays from your till, so put coins in with ",
                            NamedTextColor.GREEN))
                    .append(Component.text("/shop fund <amount>", NamedTextColor.YELLOW))
                    .append(Component.text(". What it buys lands in the chest.", NamedTextColor.GREEN)));
        }
        p.sendMessage(Component.text("A " + ShopOffer.FEE_PERCENT + "% market fee comes off each sale and goes to the "
                + "kingdom whose land the shop is on.", NamedTextColor.GRAY));
    }

    private static void refuse(SignChangeEvent e, Player p, String why) {
        e.line(0, Component.text(plain(e.line(0)), NamedTextColor.DARK_RED));
        p.sendMessage(Component.text(why, NamedTextColor.RED));
    }

    private static String plain(Component c) {
        return c == null ? "" : PlainTextComponentSerializer.plainText().serialize(c);
    }

    private static Component heading(Shop s, boolean open) {
        String text = s.selling() ? (open ? "[Shop]" : "[Sold out]") : (open ? "[Buying]" : "[Closed]");
        return Component.text(text, open ? NamedTextColor.DARK_BLUE : NamedTextColor.DARK_RED, TextDecoration.BOLD);
    }

    /** Counts the stock again and shows on the sign whether the shop can trade. */
    void refresh(Shop s) {
        Inventory inv = inventory(s);
        Block b = block(s.sign);
        if (inv == null || b == null || !(b.getState() instanceof Sign sign)) {
            return;
        }
        s.stock = count(inv, s.kind);
        boolean open = s.selling() ? s.stock >= s.offer.lot()
                : room(inv, s.kind) >= s.offer.lot() && tills.balance(s.owner).compareTo(s.offer.price()) >= 0;
        SignSide front = sign.getSide(Side.FRONT);
        Component head = heading(s, open);
        if (!head.equals(front.line(0))) {
            front.line(0, head);
            sign.update(true, false);
        }
    }

    // ---------------------------------------------------------------- visiting a shop

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || b == null || e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Shop s = at(b);
        if (s == null) {
            return;
        }
        Player p = e.getPlayer();
        boolean sign = Tag.ALL_SIGNS.isTagged(b.getType());
        if (!sign && keeps(p, s)) {
            return; // the owner goes into their own chest
        }
        e.setCancelled(true);
        refresh(s);
        new PlayerShopMenu(this, s, p).open();
    }

    /** True for the owner, and for an admin who crouches. */
    private static boolean keeps(Player p, Shop s) {
        return p.getUniqueId().equals(s.owner) || p.hasPermission("rpg.admin") && p.isSneaking();
    }

    /** Whether a shop can still be traded with from where the player stands. */
    boolean within(Player p, Shop s) {
        if (!bySign.containsKey(s.sign) || !standing(s)) {
            return false;
        }
        Location at = p.getLocation();
        return at.getWorld().getName().equals(s.sign.world())
                && at.distanceSquared(new Location(at.getWorld(), s.sign.x() + 0.5, s.sign.y() + 0.5, s.sign.z() + 0.5)) <= REACH * REACH;
    }

    String ownerName(Shop s) {
        String name = Bukkit.getOfflinePlayer(s.owner).getName();
        return name == null ? "Someone" : name;
    }

    Money till(UUID owner) {
        return tills.balance(owner);
    }

    PlayerProfile profile(Player p) {
        return profiles.get(p.getUniqueId()).orElseGet(() -> profiles.load(p.getUniqueId(), p.getName()));
    }

    /** {@code lots} lots out of a selling shop, or as many as there are and the buyer can pay for. */
    void buy(Player buyer, Shop s, int lots) {
        if (!within(buyer, s)) {
            buyer.sendMessage(Component.text("You're too far from the shop.", NamedTextColor.RED));
            buyer.closeInventory();
            return;
        }
        if (buyer.getUniqueId().equals(s.owner)) {
            buyer.sendMessage(Component.text("It's your own shop. Open the chest to take things out.", NamedTextColor.GRAY));
            return;
        }
        Inventory inv = inventory(s);
        if (inv == null) {
            return;
        }
        int lot = s.offer.lot();
        int inStock = count(inv, s.kind) / lot;
        if (inStock == 0) {
            buyer.sendMessage(Component.text("Sold out.", NamedTextColor.RED));
            refresh(s);
            return;
        }
        Purse purse = profile(buyer).purse();
        long affordable = purse.balance().copper() / s.offer.price().copper();
        int n = (int) Math.min(Math.min(lots, inStock), affordable);
        if (n <= 0) {
            buyer.sendMessage(Component.text("You can't afford it (" + s.offer.price() + ").", NamedTextColor.RED));
            return;
        }
        Money cost = s.offer.cost(n);
        purse.withdraw(cost);
        int items = n * lot;
        inv.removeItem(stacks(s.kind, items).toArray(ItemStack[]::new));
        for (ItemStack stack : stacks(s.kind, items)) {
            buyer.getInventory().addItem(stack).values()
                    .forEach(left -> buyer.getWorld().dropItem(buyer.getLocation(), left));
        }
        Money fee = ShopOffer.fee(cost);
        tills.of(s.owner).deposit(cost.minus(fee));
        landlord(s).ifPresent(k -> k.treasury().deposit(fee));
        Component what = Component.text(items + "x ", NamedTextColor.WHITE).append(s.kind.effectiveName());
        buyer.sendMessage(Component.text("Bought ", NamedTextColor.GREEN).append(what)
                .append(Component.text(" for ", NamedTextColor.GREEN)).append(Component.text(cost.toString(), NamedTextColor.YELLOW))
                .append(Component.text(".", NamedTextColor.GREEN)));
        refresh(s);
        tell(s.owner, Component.text(buyer.getName() + " bought ", NamedTextColor.GREEN).append(what)
                .append(Component.text(" from your shop. ", NamedTextColor.GREEN))
                .append(Component.text(cost.minus(fee) + " went into your till", NamedTextColor.YELLOW))
                .append(Component.text(s.stock < lot ? ", and it's sold out." : ".", NamedTextColor.GREEN)));
    }

    /** {@code lots} lots into a buying shop, or as many as the seller has and the shop has room and coin for. */
    void sell(Player seller, Shop s, int lots) {
        if (!within(seller, s)) {
            seller.sendMessage(Component.text("You're too far from the shop.", NamedTextColor.RED));
            seller.closeInventory();
            return;
        }
        if (seller.getUniqueId().equals(s.owner)) {
            seller.sendMessage(Component.text("It's your own shop. Open the chest to put things in.", NamedTextColor.GRAY));
            return;
        }
        Inventory inv = inventory(s);
        if (inv == null) {
            return;
        }
        int lot = s.offer.lot();
        int has = count(seller.getInventory(), s.kind) / lot;
        int room = room(inv, s.kind) / lot;
        Purse till = tills.of(s.owner);
        long paid = till.balance().copper() / s.offer.price().copper();
        int n = (int) Math.min(Math.min(lots, has), Math.min(room, paid));
        if (n <= 0) {
            String why = has == 0 ? "You need " + lot + " of them to sell." : room == 0 ? "The shop's chest is full."
                    : "The shop has run out of coin.";
            seller.sendMessage(Component.text(why, NamedTextColor.RED));
            refresh(s);
            return;
        }
        Money cost = s.offer.cost(n);
        int items = n * lot;
        take(seller.getInventory(), s.kind, items);
        till.withdraw(cost);
        for (ItemStack stack : stacks(s.kind, items)) {
            inv.addItem(stack).values().forEach(left -> seller.getInventory().addItem(left)); // can't happen: room was counted
        }
        Money fee = ShopOffer.fee(cost);
        profile(seller).purse().deposit(cost.minus(fee));
        landlord(s).ifPresent(k -> k.treasury().deposit(fee));
        Component what = Component.text(items + "x ", NamedTextColor.WHITE).append(s.kind.effectiveName());
        seller.sendMessage(Component.text("Sold ", NamedTextColor.GREEN).append(what)
                .append(Component.text(" for ", NamedTextColor.GREEN))
                .append(Component.text(cost.minus(fee).toString(), NamedTextColor.YELLOW))
                .append(Component.text(fee.isZero() ? "." : " (after the " + ShopOffer.FEE_PERCENT + "% fee).", NamedTextColor.GREEN)));
        refresh(s);
        tell(s.owner, Component.text(seller.getName() + " sold your shop ", NamedTextColor.GREEN).append(what)
                .append(Component.text(" for " + cost + ". Your till has " + tills.balance(s.owner) + " left.", NamedTextColor.GREEN)));
    }

    private Optional<Kingdom> landlord(Shop s) {
        return claims.owner(new ChunkPos(s.chest.world(), s.chest.x() >> 4, s.chest.z() >> 4)).flatMap(kingdoms::byId);
    }

    private static void tell(UUID who, Component text) {
        Player p = Bukkit.getPlayer(who);
        if (p != null) {
            p.sendMessage(Component.text("[Shop] ", NamedTextColor.GOLD).append(text));
        }
    }

    static int count(Inventory inv, ItemStack kind) {
        ItemStack[] contents = inv instanceof PlayerInventory pi ? pi.getStorageContents() : inv.getContents();
        int n = 0;
        for (ItemStack item : contents) {
            if (item != null && item.isSimilar(kind)) {
                n += item.getAmount();
            }
        }
        return n;
    }

    /** How many more of {@code kind} fit. */
    static int room(Inventory inv, ItemStack kind) {
        int max = kind.getMaxStackSize();
        int n = 0;
        for (ItemStack item : inv.getStorageContents()) {
            if (item == null || item.isEmpty()) {
                n += max;
            } else if (item.isSimilar(kind)) {
                n += Math.max(0, max - item.getAmount());
            }
        }
        return n;
    }

    private static List<ItemStack> stacks(ItemStack kind, int amount) {
        List<ItemStack> out = new ArrayList<>();
        int max = kind.getMaxStackSize();
        while (amount > 0) {
            int n = Math.min(max, amount);
            out.add(kind.asQuantity(n));
            amount -= n;
        }
        return out;
    }

    /** Takes {@code amount} of {@code kind} out of the player's pack (never their armour or off hand). */
    private static void take(PlayerInventory inv, ItemStack kind, int amount) {
        ItemStack[] contents = inv.getStorageContents();
        for (int i = 0; i < contents.length && amount > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || !item.isSimilar(kind)) {
                continue;
            }
            int n = Math.min(amount, item.getAmount());
            amount -= n;
            inv.setItem(i, n == item.getAmount() ? null : item.asQuantity(item.getAmount() - n));
        }
    }

    // ---------------------------------------------------------------- keeping shops safe

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!guarded(e.getBlock())) {
            return;
        }
        Shop s = at(e.getBlock());
        if (s == null) {
            return;
        }
        Player p = e.getPlayer();
        if (!p.getUniqueId().equals(s.owner) && !p.hasPermission("rpg.admin")) {
            e.setCancelled(true);
            p.sendActionBar(Component.text("This is " + ownerName(s) + "'s shop.", NamedTextColor.RED));
            return;
        }
        Key k = Key.of(e.getBlock());
        if (k.equals(s.sign) || k.equals(s.chest)) {
            remove(s);
            if (p.getUniqueId().equals(s.owner)) {
                p.sendMessage(Component.text("You closed your shop. What's left in your till stays there: ", NamedTextColor.GRAY)
                        .append(Component.text("/shop collect", NamedTextColor.YELLOW)));
            } else {
                p.sendMessage(Component.text("You closed " + ownerName(s) + "'s shop.", NamedTextColor.GRAY));
                tell(s.owner, Component.text("An admin closed your shop at " + s.sign.x() + ", " + s.sign.y() + ", " + s.sign.z()
                        + ".", NamedTextColor.YELLOW));
            }
        }
    }

    /** Nobody but the owner joins another chest onto a shop's, which would let them into it. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (bySign.isEmpty() || !(e.getBlockPlaced().getState(false) instanceof Chest)) {
            return;
        }
        for (BlockFace face : new BlockFace[] {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Shop s = byChest.get(Key.of(e.getBlockPlaced().getRelative(face)));
            if (s != null && !keeps(e.getPlayer(), s)) {
                e.setCancelled(true);
                e.getPlayer().sendActionBar(Component.text("That's " + ownerName(s) + "'s shop.", NamedTextColor.RED));
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHopper(InventoryMoveItemEvent e) {
        if (shopOf(e.getSource()) != null) {
            e.setCancelled(true); // a hopper under a shop would empty it for nothing
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        Shop s = shopOf(e.getInventory());
        if (s != null) {
            refresh(s);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(this::guarded);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(this::guarded);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (guarded(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent e) {
        if (guarded(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(this::guarded)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(this::guarded)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Money held = tills.balance(p.getUniqueId());
        if (!held.isZero()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) {
                    p.sendMessage(Component.text("[Shop] ", NamedTextColor.GOLD)
                            .append(Component.text("Your till holds " + tills.balance(p.getUniqueId()) + ". ", NamedTextColor.GREEN))
                            .append(Component.text("/shop collect", NamedTextColor.YELLOW)));
                }
            }, 100L);
        }
    }

    // ---------------------------------------------------------------- /shop

    private List<Shop> owned(UUID owner) {
        return bySign.values().stream().filter(s -> s.owner.equals(owner)).toList();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Only players have shops.");
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "collect" -> collect(p);
            case "fund", "pay", "deposit" -> fund(p, args);
            case "list" -> list(p);
            case "find" -> find(p, args);
            default -> help(p);
        }
        return true;
    }

    private void help(Player p) {
        p.sendMessage(Component.text("Player shops", NamedTextColor.GOLD, TextDecoration.BOLD));
        p.sendMessage(Component.text("To open one, put a sign on a chest or barrel and write ", NamedTextColor.GRAY)
                .append(Component.text("[shop]", NamedTextColor.WHITE))
                .append(Component.text(" on the top line, with a price under it like ", NamedTextColor.GRAY))
                .append(Component.text("5s", NamedTextColor.WHITE)).append(Component.text(" or ", NamedTextColor.GRAY))
                .append(Component.text("16 for 5s", NamedTextColor.WHITE))
                .append(Component.text(". It sells what's in the chest. Write ", NamedTextColor.GRAY))
                .append(Component.text("[buy]", NamedTextColor.WHITE))
                .append(Component.text(" instead to buy things from others; put one in the chest to show what.", NamedTextColor.GRAY)));
        line(p, "/shop collect", "move your takings to your purse");
        line(p, "/shop fund <amount>", "put coins in your till for buying shops");
        line(p, "/shop list", "your shops");
        line(p, "/shop find <item>", "the nearest shops dealing in it");
        p.sendMessage(Component.text("Your till: " + tills.balance(p.getUniqueId()) + ". Shops: "
                + owned(p.getUniqueId()).size() + "/" + MAX_SHOPS + ".", NamedTextColor.YELLOW));
    }

    private static void line(Player p, String command, String what) {
        p.sendMessage(Component.text(command, NamedTextColor.YELLOW).append(Component.text(" - " + what, NamedTextColor.GRAY)));
    }

    private void collect(Player p) {
        Purse till = tills.of(p.getUniqueId());
        Money held = till.balance();
        if (held.isZero()) {
            p.sendMessage(Component.text("Your till is empty.", NamedTextColor.GRAY));
            return;
        }
        till.withdraw(held);
        profile(p).purse().deposit(held);
        p.sendMessage(Component.text("You took " + held + " from your till.", NamedTextColor.GREEN));
        owned(p.getUniqueId()).stream().filter(s -> !s.selling()).forEach(this::refresh);
    }

    private void fund(Player p, String[] args) {
        if (args.length < 2) {
            p.sendMessage(Component.text("Say how much, like /shop fund 2g 50s.", NamedTextColor.RED));
            return;
        }
        Money amount;
        try {
            amount = Money.parse(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
        } catch (IllegalArgumentException | ArithmeticException e) {
            p.sendMessage(Component.text("Write it in coins, like 2g 50s.", NamedTextColor.RED));
            return;
        }
        Purse purse = profile(p).purse();
        if (amount.isZero() || !purse.canAfford(amount)) {
            p.sendMessage(Component.text("You have " + purse.balance() + ".", NamedTextColor.RED));
            return;
        }
        purse.withdraw(amount);
        tills.of(p.getUniqueId()).deposit(amount);
        p.sendMessage(Component.text("Your till now holds " + tills.balance(p.getUniqueId()) + ".", NamedTextColor.GREEN));
        owned(p.getUniqueId()).stream().filter(s -> !s.selling()).forEach(this::refresh);
    }

    private void list(Player p) {
        List<Shop> mine = owned(p.getUniqueId());
        if (mine.isEmpty()) {
            p.sendMessage(Component.text("You have no shops. /shop tells you how to open one.", NamedTextColor.GRAY));
            return;
        }
        p.sendMessage(Component.text("Your shops (till: " + tills.balance(p.getUniqueId()) + "):", NamedTextColor.GOLD));
        mine.stream().sorted(Comparator.comparingDouble(s -> distance(p, s))).forEach(s -> p.sendMessage(describe(p, s)));
    }

    private void find(Player p, String[] args) {
        if (args.length < 2) {
            p.sendMessage(Component.text("Say what you're after, like /shop find iron.", NamedTextColor.RED));
            return;
        }
        String wanted = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).toLowerCase(Locale.ROOT);
        List<Shop> hits = bySign.values().stream()
                .filter(s -> s.sign.world().equals(p.getWorld().getName()))
                .filter(s -> searchName(s.kind).contains(wanted))
                .filter(s -> !s.selling() || s.stock >= s.offer.lot())
                .sorted(Comparator.comparingDouble(s -> distance(p, s)))
                .limit(FOUND).toList();
        if (hits.isEmpty()) {
            p.sendMessage(Component.text("Nobody in this world has a shop for \"" + wanted + "\" with any in stock.", NamedTextColor.GRAY));
            return;
        }
        p.sendMessage(Component.text("Shops for \"" + wanted + "\", nearest first:", NamedTextColor.GOLD));
        hits.forEach(s -> p.sendMessage(describe(p, s)));
    }

    private Component describe(Player p, Shop s) {
        String where = s.sign.x() + ", " + s.sign.y() + ", " + s.sign.z();
        double d = distance(p, s);
        String away = d == Double.MAX_VALUE ? s.sign.world() : (int) d + " blocks";
        String state = s.selling() ? s.stock + " in stock" : "buying";
        return Component.text(" " + (s.selling() ? "Sells " : "Buys "), NamedTextColor.GRAY)
                .append(s.kind.effectiveName().colorIfAbsent(NamedTextColor.WHITE))
                .append(Component.text(" " + s.offer.priceText(), NamedTextColor.YELLOW))
                .append(Component.text(" - " + ownerName(s) + ", " + state + ", at " + where + " (" + away + ")", NamedTextColor.GRAY));
    }

    private static double distance(Player p, Shop s) {
        Location at = p.getLocation();
        if (!at.getWorld().getName().equals(s.sign.world())) {
            return Double.MAX_VALUE;
        }
        double dx = at.getX() - s.sign.x();
        double dz = at.getZ() - s.sign.z();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static String searchName(ItemStack kind) {
        String name = kind.getType().getKey().getKey().replace('_', ' ');
        var custom = kind.getItemMeta() == null ? null : kind.getItemMeta().displayName();
        return (name + " " + (custom == null ? "" : plain(custom))).toLowerCase(Locale.ROOT);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return java.util.stream.Stream.of("collect", "fund", "list", "find")
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
