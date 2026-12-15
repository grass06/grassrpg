package dev.minigame.rpg.worldgen;

import java.util.List;
import java.util.Map;

/**
 * A finished building, drawn facing north on a lot whose front-left corner is the origin.
 *
 * @param blocks   block states by position
 * @param signs    what the signs among them say
 * @param entrance x of the way in, on the front edge
 * @param spots    where people stand: each is reached by walking in at the entrance, straight back and
 *                 then sideways
 */
public record Design(Map<Pos, String> blocks, Map<Pos, String> signs, int entrance, List<Pos> spots) {
}
