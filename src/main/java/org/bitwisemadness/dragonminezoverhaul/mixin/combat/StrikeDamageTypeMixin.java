//? if forge {
package org.bitwisemadness.dragonminezoverhaul.mixin.combat;

import com.dragonminez.common.events.DMZEvent.DamageSourceType;
import com.dragonminez.server.events.players.combat.StrikeAttackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Strike attacks tag their damage as MELEE, not STRIKE (overhaul issue
 * #1, WP2f): the three-way DMZ taxonomy already exists, so mitigation
 * (`CombatEvent`) and passives (`PassiveEventHandler`, Unversed) now
 * see strike hits through the melee channel. Every STRIKE emission in
 * this handler flows through one constructor - `DamageModifyEvent`
 * with the type as its last argument - so one ModifyArg at index 4
 * covers all four emit sites (field reads cannot be redirected in
 * plain Mixin; the constructor argument can). StrikeAttackHandler is
 * the jar's only STRIKE emitter (audited). This is the ftb#23 answer:
 * strike attacks are melee-typed damage.
 */
@Mixin(value = StrikeAttackHandler.class, remap = false)
public final class StrikeDamageTypeMixin {

    private StrikeDamageTypeMixin() {
    }

    @ModifyArg(method = {"strikeHitDamage", "slamGround", "lambda$startStrike$9",
                    "lambda$clashStrikeDamage$3"},
            remap = false, at = @At(
            value = "INVOKE",
            target = "Lcom/dragonminez/common/events/DMZEvent$DamageModifyEvent;"
                    + "<init>(Lnet/minecraft/world/entity/player/Player;"
                    + "Lnet/minecraft/world/entity/LivingEntity;DD"
                    + "Lcom/dragonminez/common/events/DMZEvent$DamageSourceType;)V"),
            index = 4)
    private static DamageSourceType cultivation$strikeIsMeleeTyped(
            DamageSourceType type) {
        return type == DamageSourceType.STRIKE ? DamageSourceType.MELEE : type;
    }
}
//?}
