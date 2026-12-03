package net.arna.jcraft.api.stand;

import net.minecraft.world.entity.LivingEntity;

/**
 * Capability interface for Stands that inflict C-Moon's delayed surface-inversion damage.
 */
public interface IInversionCapable {
    void addInversion(LivingEntity target, int time, float damage, boolean slow);
}
