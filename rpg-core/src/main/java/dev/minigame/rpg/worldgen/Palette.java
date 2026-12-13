package dev.minigame.rpg.worldgen;

/**
 * The material palette a kingdom is built from. Values are Bukkit material names (resolved at build
 * time) so this layer carries no Bukkit dependency and stays unit-testable.
 */
public record Palette(String wall, String floor, String roof, String accent) {
}
