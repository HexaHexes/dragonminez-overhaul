//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Pins the character identity source's decision table (charter issue #36
 * step 7, issue #53): ACCOUNT always answers the account path; AUTO and
 * CHARACTER consult the provider when it is installed - a resolved
 * character appends the identity suffix, an unresolved one answers null
 * (pending) and an absent provider degrades to the account path. The
 * provider is injected, so no mod loader is anywhere in sight.
 */
class CharacterIdentityTest {

    private static final UUID PLAYER = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    private static final String CHARACTER_ID = "77777777-8888-9999-aaaa-bbbbbbbbbbbb";

    private static CharacterIdentity source(boolean present, boolean hasCharacter) {
        return new CharacterIdentity(() -> present,
                player -> hasCharacter ? Optional.of(CHARACTER_ID) : Optional.empty());
    }

    @Test
    void theAccountIdentityAlwaysAnswersTheAccountPath() {
        assertEquals("", CharacterIdentityTest.source(true, true)
                .suffix(Identity.ACCOUNT, PLAYER), "with the provider and a character");
        assertEquals("", CharacterIdentityTest.source(false, false)
                .suffix(Identity.ACCOUNT, PLAYER), "and without either");
    }

    @Test
    void aResolvedCharacterAppendsTheProviderSuffix() {
        assertEquals("@dmzcharacterslots@" + CHARACTER_ID,
                CharacterIdentityTest.source(true, true).suffix(Identity.AUTO, PLAYER),
                "AUTO keys the active character");
        assertEquals("@dmzcharacterslots@" + CHARACTER_ID,
                CharacterIdentityTest.source(true, true).suffix(Identity.CHARACTER, PLAYER),
                "so does CHARACTER");
    }

    @Test
    void anUnresolvedCharacterWithAProviderAnswersPending() {
        assertNull(CharacterIdentityTest.source(true, false).suffix(Identity.AUTO, PLAYER),
                "AUTO with a provider but no character is pending");
        assertNull(CharacterIdentityTest.source(true, false).suffix(Identity.CHARACTER, PLAYER),
                "and so is CHARACTER");
    }

    @Test
    void anAbsentProviderDegradesToTheAccountPath() {
        assertEquals("", CharacterIdentityTest.source(false, false).suffix(Identity.AUTO, PLAYER),
                "AUTO without the provider shares the account timer");
        assertEquals("", CharacterIdentityTest.source(false, false)
                .suffix(Identity.CHARACTER, PLAYER), "so does CHARACTER");
    }
}
//?}
