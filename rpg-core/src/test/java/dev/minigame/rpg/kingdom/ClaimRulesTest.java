package dev.minigame.rpg.kingdom;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClaimRulesTest {

    private final UUID owner = UUID.randomUUID();
    private final UUID enemy = UUID.randomUUID();
    private final WarService wars = new WarService();

    @Test
    void wildernessIsOpenToAll() {
        assertTrue(ClaimRules.canModify(Optional.empty(), Optional.empty(), wars));
        assertTrue(ClaimRules.canModify(Optional.empty(), Optional.of(enemy), wars));
    }

    @Test
    void onlyMembersBuildOnTheirLandInPeacetime() {
        assertTrue(ClaimRules.canModify(Optional.of(owner), Optional.of(owner), wars));
        assertFalse(ClaimRules.canModify(Optional.of(owner), Optional.of(enemy), wars));
        assertFalse(ClaimRules.canModify(Optional.of(owner), Optional.empty(), wars), "kingdomless outsider");
    }

    @Test
    void anActiveWarOpensTheEnemyLandToSiege() {
        War w = wars.declare(enemy, owner);
        assertFalse(ClaimRules.canModify(Optional.of(owner), Optional.of(enemy), wars), "declared only");
        wars.activate(w.id());
        assertTrue(ClaimRules.canModify(Optional.of(owner), Optional.of(enemy), wars));
        wars.end(w.id(), WarOutcome.TRUCE);
        assertFalse(ClaimRules.canModify(Optional.of(owner), Optional.of(enemy), wars), "peace again");
    }
}
