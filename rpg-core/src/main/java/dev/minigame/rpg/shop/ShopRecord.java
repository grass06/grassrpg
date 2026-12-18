package dev.minigame.rpg.shop;

import java.util.UUID;

/**
 * A player's shop as it is saved: where its sign and chest stand, whose it is, what it offers and the
 * item it deals in (as the server's own item bytes). {@code stock} is how many were in the chest when
 * last looked at, for finding shops whose chunks aren't loaded.
 */
public record ShopRecord(String world, int signX, int signY, int signZ, int chestX, int chestY, int chestZ,
                         UUID owner, ShopOffer.Mode mode, int lot, long price, byte[] kind, int stock) {
}
