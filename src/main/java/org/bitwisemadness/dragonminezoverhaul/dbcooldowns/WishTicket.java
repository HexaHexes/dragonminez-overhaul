//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

/**
 * A pending cooldown spend: the set and the store key its timer will begin
 * under, allocated before the grant runs and committed only when the grant
 * succeeds (charter issue #36 step 2). Allocating writes nothing, which is
 * what makes a rejected selection cost nothing.
 *
 * @param set the ball set the wish was made on
 * @param key the store key the timer begins under
 */
public record WishTicket(BallSet set, String key) {
}
//?}
