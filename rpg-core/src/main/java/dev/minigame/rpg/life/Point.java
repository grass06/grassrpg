package dev.minigame.rpg.life;

/** A position in a world, free of Bukkit so movement logic stays unit-testable. */
public record Point(double x, double y, double z) {
}
