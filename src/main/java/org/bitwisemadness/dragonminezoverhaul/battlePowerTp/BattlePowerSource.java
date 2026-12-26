//? if forge {
package org.bitwisemadness.dragonminezoverhaul.battlePowerTp;

/**
 * Which battle power a TP scaling run reads (charter issue #42, step 1;
 * the absorbed mod's settings model, re-declared as our own enum).
 *
 * <p>{@code BASE_FORM} is the underlying strength - transformations
 * excluded; the absorbed mod's {@code transformations off} command sets
 * exactly this (there is no separate toggle storage - the command aliases
 * the source, pinned from its bytecode). {@code CURRENT_FORM} is the
 * active battle power including whatever form the player wears.</p>
 */
public enum BattlePowerSource {

    /** The underlying strength: transformations excluded. */
    BASE_FORM,

    /** The active battle power: the worn form's transformations count. */
    CURRENT_FORM
}
//?}
