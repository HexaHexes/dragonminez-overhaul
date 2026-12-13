//? if forge {
package org.bitwisemadness.dragonminezoverhaul.client;

import com.dragonminez.client.flight.CombatFlightHandler;
import com.dragonminez.common.init.EntityAttributes;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Status;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.phys.Vec3;
import org.bitwisemadness.dragonminezoverhaul.mixin.client.CombatFlightHandlerAccessor;

/**
 * Applies the server's combat-flight dash impulse on the client
 * (design derived from DragonMineZ-Overhaul by Lirou Mage, GPL-3.0 -
 * see CREDITS.txt): re-checks the combat-flight state, pushes DMZ's
 * flight controller with the impulse vector, and pins the sustained
 * direction so the controller keeps the dash line instead of eating
 * the velocity next tick. Client-only; reached through the packet's
 * DistExecutor, so a dedicated server never loads this class.
 */
public final class DashImpulseClient {

    private DashImpulseClient() {
    }

    /**
     * @param direction 0 forward, 1 back, 2 left, 3 right
     */
    public static void apply(int direction) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return;
        }
        StatsData data = com.dragonminez.common.stats.StatsProvider
                .get(StatsCapability.INSTANCE, player)
                .resolve()
                .orElse(null);
        if (data == null || !data.getStatus().isHasCreatedCharacter()
                || !data.getSkills().isSkillActive("fly")
                || data.getStatus().getFlightMode() != Status.FLIGHT_COMBAT) {
            return;
        }
        Vec3 vector = impulseVector(player, direction);
        double distance = impulseDistance(player, data);
        if (vector.lengthSqr() <= 1.0E-6D || distance <= 0.0D) {
            return;
        }
        CombatFlightHandler.injectKnockback(vector.normalize().scale(distance));
        CombatFlightHandlerAccessor.cultivation$setSustainedDir(direction);
        player.fallDistance = 0.0F;
    }

    private static Vec3 impulseVector(LocalPlayer player, int direction) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        Vec3 right = forward.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();
        return switch (direction) {
            case 1 -> forward.scale(-1.0D);
            case 2 -> right.scale(-1.0D);
            case 3 -> right;
            default -> forward;
        };
    }

    private static double impulseDistance(LocalPlayer player, StatsData data) {
        int flyLevel = Math.max(0, data.getSkills().getSkillLevel("fly"));
        AttributeInstance flySpeed = player.getAttribute(EntityAttributes.FLY_SPEED.get());
        double value = flySpeed == null ? 0.0D : flySpeed.getValue();
        double scale = value <= 0.0D ? 1.0D : Mth.clamp((float) (value / 0.35D), 0.25F, 4.0F);
        return scale * (1.0D + 0.2D * flyLevel);
    }
}
//?}
