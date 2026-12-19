//? if forge {
package org.bitwisemadness.dragonminezoverhaul.dbcooldowns;

/**
 * Which clock a deadline counts down against.
 *
 * <p>Both clocks measure real time; they differ in when that time is
 * allowed to pass. The value is persisted with the timers (charter issue
 * #36 step 1).</p>
 */
public enum TimeMode {

    /** Wall-clock time: a deadline lapses while the server is down. */
    REALTIME,

    /** Wall-clock time banked only while the account is online. */
    PLAYTIME
}
//?}
