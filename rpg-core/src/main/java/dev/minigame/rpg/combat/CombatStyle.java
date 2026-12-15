package dev.minigame.rpg.combat;

/** How a blow is dealt. Each style trains its own skill, so anyone can fight; a combat job makes you good at one. */
public enum CombatStyle {
    MELEE("melee"), RANGED("archery"), MAGIC("magic");

    private final String skillId;

    CombatStyle(String skillId) {
        this.skillId = skillId;
    }

    public String skillId() {
        return skillId;
    }
}
