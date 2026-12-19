//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/**
 * Pins the ownership tag's round-trip and staleness (charter issue #36
 * step 2): the claim written at summon reads back as the same account,
 * matches nobody else, and a claim naming a different account is stale
 * rather than absent.
 */
class WishOwnerTest {

    private static final UUID OWNER = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID OTHER = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");

    @Test
    void theClaimRoundTripsThroughTheTag() {
        CompoundTag tag = new CompoundTag();

        WishOwner.write(tag, OWNER);

        assertEquals(OWNER, WishOwner.readUuid(tag), "the claim reads back");
        assertTrue(WishOwner.matches(tag, OWNER), "the owner matches");
        assertFalse(WishOwner.isStale(tag, OWNER), "the owner is never stale");
    }

    @Test
    void anotherAccountDoesNotMatchAndReadsAsStale() {
        CompoundTag tag = new CompoundTag();
        WishOwner.write(tag, OWNER);

        assertFalse(WishOwner.matches(tag, OTHER), "a stranger does not match");
        assertTrue(WishOwner.isStale(tag, OTHER),
                "a claim naming someone else is stale, not absent");
    }

    @Test
    void anAbsentClaimIsNeitherMatchNorStale() {
        CompoundTag tag = new CompoundTag();

        assertNull(WishOwner.readUuid(tag), "an empty tag carries no claim");
        assertFalse(WishOwner.matches(tag, OWNER), "nothing to match");
        assertFalse(WishOwner.isStale(tag, OWNER),
                "absent is the fallback state, not a mismatch");
    }

    @Test
    void aCorruptClaimReadsAsNoClaimRatherThanFailing() {
        CompoundTag tag = new CompoundTag();
        tag.putString(WishOwner.TAG, "not-a-uuid");

        assertNull(WishOwner.readUuid(tag), "garbage reads as no claim");
        assertFalse(WishOwner.matches(tag, OWNER));
        assertFalse(WishOwner.isStale(tag, OWNER));
    }
}
//?}
