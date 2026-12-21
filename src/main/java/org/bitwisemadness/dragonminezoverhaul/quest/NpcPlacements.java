//? if forge {
package org.bitwisemadness.dragonminezoverhaul.quest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DragonMine Z's NPC placement data ({@code <world>/dragonminez/npcs/placements.json},
 * written by DMZ's own {@code NPCPlacementManager} at server start): parsed
 * here because that manager exposes no read API (issue #29). Every field
 * is DMZ's own data - nothing is derived from the absorbed mod's tables.
 *
 * <p>A row may carry a {@code structure} instead of coordinates; the
 * resolver turns that into an anchor through DMZ's structure lookup, with
 * {@code x/y/z} as offsets when {@code relative_to_spawn} says so.</p>
 */
public final class NpcPlacements {

    /**
     * One placement row, with only the fields a marker anchor needs.
     *
     * @param id the placement's own id
     * @param entity the placed entity's registry id
     * @param npcId the quest-facing npc id objectives refer to
     * @param dimension the dimension the npc lives in
     * @param structure the structure the npc anchors to, when set
     * @param relativeToSpawn whether x/y/z are offsets from spawn
     * @param x the x coordinate or offset
     * @param y the y coordinate or offset
     * @param z the z coordinate or offset
     */
    public record NpcPlacement(String id, String entity, String npcId,
                               String dimension, String structure,
                               boolean relativeToSpawn, Double x, Double y, Double z) {
    }

    private NpcPlacements() {
    }

    /**
     * Parses a placements document into rows.
     *
     * @param json the file's text
     * @return every parseable row, in file order
     */
    public static List<NpcPlacement> parse(String json) {
        List<NpcPlacement> placements = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return placements;
        }
        JsonElement root = JsonParser.parseString(json);
        JsonArray rows = root.isJsonArray() ? root.getAsJsonArray()
                : root.getAsJsonObject().getAsJsonArray("placements");
        if (rows == null) {
            return placements;
        }
        for (JsonElement element : rows) {
            if (!element.isJsonObject()) {
                continue;
            }
            placements.add(read(element.getAsJsonObject()));
        }
        return placements;
    }

    /**
     * The first row an npc id matches - the anchor quests point at.
     *
     * @param placements the parsed rows
     * @param npcId the objective's npc id
     * @return the first matching row, or empty
     */
    public static Optional<NpcPlacement> byNpcId(List<NpcPlacement> placements,
            String npcId) {
        for (NpcPlacement placement : placements) {
            if (placement.npcId() != null && placement.npcId().equals(npcId)) {
                return Optional.of(placement);
            }
        }
        return Optional.empty();
    }

    private static NpcPlacement read(JsonObject row) {
        return new NpcPlacement(
                string(row, "id"),
                string(row, "entity"),
                string(row, "npc_id"),
                string(row, "dimension"),
                string(row, "structure"),
                bool(row, "relative_to_spawn"),
                number(row, "x"),
                number(row, "y"),
                number(row, "z"));
    }

    private static String string(JsonObject row, String field) {
        JsonElement value = row.get(field);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    private static boolean bool(JsonObject row, String field) {
        JsonElement value = row.get(field);
        return value != null && value.isJsonPrimitive() && value.getAsBoolean();
    }

    private static Double number(JsonObject row, String field) {
        JsonElement value = row.get(field);
        return value == null || value.isJsonNull() || !value.isJsonPrimitive()
                ? null : value.getAsDouble();
    }
}
//?}
