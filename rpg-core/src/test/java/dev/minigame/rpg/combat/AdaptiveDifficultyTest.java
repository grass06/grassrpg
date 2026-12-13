package dev.minigame.rpg.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AdaptiveDifficultyTest {

    @Test
    void startsNeutral() {
        AdaptiveDifficulty d = new AdaptiveDifficulty();
        assertEquals(0.5, d.difficulty(), 1e-9);
    }

    @Test
    void risesWhenThePlayerDominates() {
        AdaptiveDifficulty d = new AdaptiveDifficulty();
        for (int i = 0; i < 20; i++) {
            d.record(1.0); // player crushing it
        }
        assertTrue(d.difficulty() > 0.8, "should ramp up for a strong player, was " + d.difficulty());
    }

    @Test
    void fallsWhenThePlayerStruggles() {
        AdaptiveDifficulty d = new AdaptiveDifficulty();
        for (int i = 0; i < 20; i++) {
            d.record(0.0); // player losing badly
        }
        assertTrue(d.difficulty() < 0.2, "should ease off for a struggling player, was " + d.difficulty());
    }

    @Test
    void staysBounded() {
        AdaptiveDifficulty d = new AdaptiveDifficulty();
        for (int i = 0; i < 1000; i++) {
            d.record(5.0);   // out-of-range high
        }
        assertTrue(d.difficulty() <= 1.0);
        for (int i = 0; i < 1000; i++) {
            d.record(-5.0);  // out-of-range low
        }
        assertTrue(d.difficulty() >= 0.0);
    }

    @Test
    void reactsGraduallyNotInstantly() {
        AdaptiveDifficulty d = new AdaptiveDifficulty();
        double before = d.difficulty();
        d.record(1.0);
        double after = d.difficulty();
        assertTrue(after > before, "one strong round should nudge difficulty up");
        assertTrue(after < 1.0, "but not jump straight to max from neutral");
    }

    @Test
    void derivedParametersTrackDifficultyMonotonically() {
        AdaptiveDifficulty easy = new AdaptiveDifficulty();
        for (int i = 0; i < 40; i++) easy.record(0.0);
        AdaptiveDifficulty hard = new AdaptiveDifficulty();
        for (int i = 0; i < 40; i++) hard.record(1.0);

        assertTrue(hard.healthMultiplier() > easy.healthMultiplier());
        assertTrue(hard.mitigation() > easy.mitigation());
        assertTrue(hard.dodgeChance() > easy.dodgeChance());
        // sane ranges
        assertTrue(easy.dodgeChance() >= 0.0 && hard.dodgeChance() <= 0.5);
        assertTrue(easy.healthMultiplier() >= 0.5 && hard.healthMultiplier() <= 3.0);
    }
}
