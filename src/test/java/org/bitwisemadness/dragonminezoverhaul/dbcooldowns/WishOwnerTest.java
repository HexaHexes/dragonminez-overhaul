//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/**
 * Pins the ownership tag's round-trip and staleness (charter issue #36
 * step 2; the identity shape is step 7's, issue #53): the claim written at
 * summon reads back as the same identity, matches nobody else, and a claim
 * naming a different identity is stale rather than absent. The identity
 * string is the account uuid first, then any character suffix.
 */
class WishOwnerTest {

    private static final String OWNER =
            "11111111-2222-3333-4444-555555555555";
    private static final String OWNER_CHARACTER = OWNER
            + "@dmzcharacterslots@77777777-8888-9999-aaaa-bbbbbbbbbbbb";
    private static final String OTHER_CHARACTER = OWNER
            + "@dmzcharacterslots@cccccccc-dddd-eeee-ffff-000000000000";
    private static final String OTHER_ACCOUNT =
            "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";

    @Test
    void theClaimRoundTripsThroughTheTag() {
        CompoundTag tag = new CompoundTag();

        WishOwner.write(tag, OWNER_CHARACTER);

        assertEquals(OWNER_CHARACTER, WishOwner.readIdentity(tag), "the claim reads back");
        assertTrue(WishOwner.matches(tag, OWNER_CHARACTER), "the summoning identity matches");
        assertFalse(WishOwner.isStale(tag, OWNER_CHARACTER), "the owner is never stale");
    }

    @Test
    void theAccountPathClaimsTheBareUuid() {
        CompoundTag tag = new CompoundTag();

        WishOwner.write(tag, OWNER);

        assertEquals(OWNER, WishOwner.readIdentity(tag));
        assertTrue(WishOwner.matches(tag, OWNER));
        assertTrue(WishOwner.isStale(tag, OWNER_CHARACTER),
                "a character identity is not the account claim");
    }

    @Test
    void aCharacterSwitchReadsAsStaleNotAbsent() {
        CompoundTag tag = new CompoundTag();
        WishOwner.write(tag, OWNER_CHARACTER);

        assertFalse(WishOwner.matches(tag, OTHER_CHARACTER), "the new slot does not match");
        assertTrue(WishOwner.isStale(tag, OTHER_CHARACTER),
                "a claim naming another character is stale, not absent");
    }

    @Test
    void anotherAccountDoesNotMatchAndReadsAsStale() {
        CompoundTag tag = new CompoundTag();
        WishOwner.write(tag, OWNER_CHARACTER);

        assertFalse(WishOwner.matches(tag, OTHER_ACCOUNT), "a stranger does not match");
        assertTrue(WishOwner.isStale(tag, OTHER_ACCOUNT));
    }

    @Test
    void anAbsentClaimIsNeitherMatchNorStale() {
        CompoundTag tag = new CompoundTag();

        assertNull(WishOwner.readIdentity(tag), "an empty tag carries no claim");
        assertFalse(WishOwner.matches(tag, OWNER_CHARACTER), "nothing to match");
        assertFalse(WishOwner.isStale(tag, OWNER_CHARACTER),
                "absent is the fallback state, not a mismatch");
    }

    @Test
    void aCorruptClaimReadsAsNoClaimRatherThanFailing() {
        CompoundTag tag = new CompoundTag();
        tag.putString(WishOwner.TAG, "not-a-uuid");

        assertNull(WishOwner.readIdentity(tag), "garbage reads as no claim");
        assertFalse(WishOwner.matches(tag, OWNER_CHARACTER));
        assertFalse(WishOwner.isStale(tag, OWNER_CHARACTER));
    }

    @Test
    void theIdentityStringParsesIntoUuidAndSuffix() {
        Optional<CharacterIdentity.UuidSuffix> parsed = CharacterIdentity.parse(OWNER_CHARACTER);

        assertTrue(parsed.isPresent(), "a claimed identity parses");
        assertEquals(java.util.UUID.fromString(OWNER), parsed.get().uuid(),
                "the uuid leads");
        assertEquals("@dmzcharacterslots@77777777-8888-9999-aaaa-bbbbbbbbbbbb",
                parsed.get().suffix(), "the character suffix follows");

        Optional<CharacterIdentity.UuidSuffix> bare = CharacterIdentity.parse(OWNER);
        assertTrue(bare.isPresent());
        assertEquals("", bare.get().suffix(), "the account path carries no suffix");
        assertTrue(CharacterIdentity.parse("too-short").isEmpty(),
                "a value shorter than a uuid is not an identity");
        assertTrue(CharacterIdentity.parse(
                "zzzzzzzz-zzzz-zzzz-zzzz-zzzzzzzzzzzz@dmzcharacterslots@c").isEmpty(),
                "a non-uuid lead is not an identity");
    }
}
//?}
