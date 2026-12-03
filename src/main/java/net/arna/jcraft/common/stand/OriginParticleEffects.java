package net.arna.jcraft.common.stand;

import net.arna.jcraft.common.entity.stand.OriginEntity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Client-side particle & state VFX helper for {@link OriginEntity}.
 * Uses only common Minecraft particle options (zero client package imports).
 */
public final class OriginParticleEffects {
    private OriginParticleEffects() {}

    public static void tickClientParticles(
            final OriginEntity origin,
            final boolean firstPerson,
            final boolean pilotSqueezed) {
        final Level level = origin.level();
        final RandomSource random = origin.getRandom();
        final int tickCount = origin.tickCount;
        final int skin = origin.getSkin();
        final boolean customGlow = origin.hasCustomGlowRgb();
        final Vector3f c = origin.getAuraColor();
        final int packedColor;
        if (customGlow) {
            packedColor = origin.getCustomGlowRgb();
        } else if (skin == 4) {
            packedColor = (tickCount % 6 == 0) ? 0xD8E0F4 : 0x0A0A10;
        } else if (skin == 5) {
            packedColor = (tickCount % 4 == 0) ? 0xFFFDF2 : 0xFFD94A;
        } else {
            packedColor = ((int) (clamp01(c.x) * 255) << 16)
                    | ((int) (clamp01(c.y) * 255) << 8)
                    | (int) (clamp01(c.z) * 255);
        }
        final Vec3 pos = origin.position();

        if (tickCount >= 1 && tickCount <= 24) {
            spawnSkinSummonParticles(level, random, tickCount, skin, customGlow, packedColor, pos);
        }

        final boolean suppressCenterDust = (firstPerson && (origin.getMoveStun() > 0 || origin.blocking))
                || pilotSqueezed;
        if (tickCount % 2 == 0 && !suppressCenterDust) {
            DustParticleOptions auraDust = new DustParticleOptions(packedColor, 1.15f);
            double angle = (tickCount * 0.28) % (Math.PI * 2.0);
            double r = 0.78;
            level.addParticle(auraDust,
                    pos.x + Math.cos(angle) * r,
                    pos.y + 0.55 + (random.nextDouble() * 1.15),
                    pos.z + Math.sin(angle) * r,
                    0.0, 0.025, 0.0);
        }
        if (tickCount % 5 == 0 && !suppressCenterDust) {
            var ambient = (skin == 4) ? ParticleTypes.SMOKE
                    : (skin == 5 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL);
            level.addParticle(ambient,
                    pos.x + (random.nextDouble() - 0.5) * 0.9,
                    pos.y + 0.3 + random.nextDouble() * 1.4,
                    pos.z + (random.nextDouble() - 0.5) * 0.9,
                    0.0, skin == 5 ? 0.015 : 0.03, 0.0);
        }
        if (origin.blocking) {
            spawnBlockHaloParticles(origin, firstPerson, skin, packedColor, pos);
        } else if (origin.getMoveStun() > 0) {
            spawnCombatStateParticles(origin, firstPerson, skin, packedColor, pos);
        }
    }

    private static void spawnBlockHaloParticles(
            final OriginEntity origin,
            final boolean firstPerson,
            final int skin,
            final int packedColor,
            final Vec3 pos) {
        if (origin.tickCount % 2 != 0) {
            return;
        }
        final Level level = origin.level();
        final Vec3 fwd = origin.getLookAngle();
        final Vec3 rightVec = horizontalRight(fwd);
        final Vec3 upVec = fwd.cross(rightVec).normalize();
        final Vec3 shieldCenter = pos.add(fwd.scale(0.88)).add(0.0, 1.18, 0.0);
        final DustParticleOptions haloDust = new DustParticleOptions(packedColor, firstPerson ? 0.68f : 1.10f);
        final double radius = firstPerson ? 1.12 : 0.82;
        final double spin = origin.tickCount * 0.14;
        for (int i = 0; i < 8; i++) {
            double ang = spin + i * (Math.PI * 2.0 / 8.0);
            Vec3 p = shieldCenter
                    .add(rightVec.scale(Math.cos(ang) * radius))
                    .add(upVec.scale(Math.sin(ang) * radius));
            level.addParticle(haloDust, p.x, p.y, p.z, fwd.x * 0.03, 0.01, fwd.z * 0.03);
        }
        if (!firstPerson && origin.tickCount % 4 == 0) {
            var core = (skin == 4) ? ParticleTypes.SMOKE
                    : (skin == 5 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL);
            level.addParticle(core, shieldCenter.x, shieldCenter.y, shieldCenter.z, 0.0, 0.015, 0.0);
        }
    }

    private static void spawnCombatStateParticles(
            final OriginEntity origin,
            final boolean fp,
            final int skin,
            final int packedColor,
            final Vec3 pos) {
        final Level level = origin.level();
        final RandomSource random = origin.getRandom();
        final int tickCount = origin.tickCount;
        final Vec3 fwd = origin.getLookAngle();
        final Vec3 rightVec = horizontalRight(fwd);
        final int ms = origin.getMoveStun();
        final var spark = (skin == 4) ? ParticleTypes.SOUL_FIRE_FLAME
                : (skin == 5 ? ParticleTypes.END_ROD : ParticleTypes.CRIT);
        final var ambientBurst = (skin == 4) ? ParticleTypes.LARGE_SMOKE
                : (skin == 5 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL);

        switch (origin.getState()) {
            case BARRAGE -> {
                if (fp) {
                    DustParticleOptions peripheralStreak = new DustParticleOptions(packedColor, 0.62f);
                    double sideSign = (tickCount % 2 == 0) ? 1.0 : -1.0;
                    double side = sideSign * (0.95 + random.nextDouble() * 0.40);
                    double lift = 0.55 + random.nextDouble() * 0.50;
                    double dist = 1.05 + random.nextDouble() * 0.55;
                    level.addParticle(peripheralStreak,
                            pos.x + fwd.x * dist + rightVec.x * side,
                            pos.y + lift,
                            pos.z + fwd.z * dist + rightVec.z * side,
                            fwd.x * 0.45, fwd.y * 0.35, fwd.z * 0.45);
                    if (tickCount % 2 == 0) {
                        double sSide = -sideSign * (0.90 + random.nextDouble() * 0.40);
                        level.addParticle(spark,
                                pos.x + fwd.x * 1.25 + rightVec.x * sSide,
                                pos.y + 0.65 + random.nextDouble() * 0.40,
                                pos.z + fwd.z * 1.25 + rightVec.z * sSide,
                                fwd.x * 0.50, fwd.y * 0.35 + 0.02, fwd.z * 0.50);
                    }
                    break;
                }
                DustParticleOptions punchStreak = new DustParticleOptions(packedColor, 1.18f);
                for (int p = 0; p < 2; p++) {
                    double side = ((p + tickCount) % 2 == 0 ? 1.0 : -1.0) * (0.45 + random.nextDouble() * 0.50);
                    double lift = 0.80 + random.nextDouble() * 0.85;
                    double dist = 1.05 + random.nextDouble() * 0.70;
                    double px = pos.x + fwd.x * dist + rightVec.x * side;
                    double py = pos.y + lift;
                    double pz = pos.z + fwd.z * dist + rightVec.z * side;
                    level.addParticle(punchStreak, px, py, pz,
                            fwd.x * 0.48 + (random.nextDouble() - 0.5) * 0.05,
                            fwd.y * 0.38 + (random.nextDouble() - 0.5) * 0.04,
                            fwd.z * 0.48 + (random.nextDouble() - 0.5) * 0.05);
                }
                double sSide = (tickCount % 2 == 0 ? 0.5 : -0.5) * (0.5 + random.nextDouble() * 0.6);
                level.addParticle(spark,
                        pos.x + fwd.x * 1.35 + rightVec.x * sSide,
                        pos.y + 0.85 + random.nextDouble() * 0.85,
                        pos.z + fwd.z * 1.35 + rightVec.z * sSide,
                        fwd.x * 0.55, fwd.y * 0.45 + 0.03, fwd.z * 0.55);
                if (tickCount % 3 == 0) {
                    Vec3 upVec = fwd.cross(rightVec).normalize();
                    Vec3 ringCenter = pos.add(fwd.scale(1.18)).add(0.0, 1.15, 0.0);
                    ParticleOptions airRing = (skin == 4) ? ParticleTypes.SMOKE
                            : (skin == 5 ? ParticleTypes.END_ROD : new DustParticleOptions(0xF5EEFF, 0.78f));
                    for (int i = 0; i < 8; i++) {
                        double ang = i * (Math.PI * 2.0 / 8.0) + tickCount * 0.3;
                        Vec3 radial = rightVec.scale(Math.cos(ang)).add(upVec.scale(Math.sin(ang)));
                        Vec3 pt = ringCenter.add(radial.scale(0.58));
                        level.addParticle(i % 2 == 0 ? punchStreak : airRing,
                                pt.x, pt.y, pt.z,
                                fwd.x * 0.34 + radial.x * 0.08,
                                fwd.y * 0.30 + radial.y * 0.08,
                                fwd.z * 0.34 + radial.z * 0.08);
                    }
                }
                if (tickCount % 2 == 0) {
                    double wSide = (random.nextBoolean() ? 1.0 : -1.0) * (0.65 + random.nextDouble() * 0.45);
                    level.addParticle(ambientBurst,
                            pos.x - fwd.x * 0.45 + rightVec.x * wSide,
                            pos.y + 0.8 + random.nextDouble() * 0.9,
                            pos.z - fwd.z * 0.45 + rightVec.z * wSide,
                            -fwd.x * 0.14, 0.03, -fwd.z * 0.14);
                }
            }
            case HEAVY, OVERWRITE -> {
                Vec3 fistPos = pos.add(rightVec.scale(fp ? 0.92 : 0.62)).add(fwd.scale(fp ? 0.85 : 0.45)).add(0.0, fp ? 0.95 : 1.18, 0.0);
                if (ms > 10) {
                    DustParticleOptions chargeDust = new DustParticleOptions(packedColor, fp ? 0.65f : 1.40f);
                    int arcCount = fp ? 3 : 5;
                    for (int i = 0; i < arcCount; i++) {
                        double ang = tickCount * 0.52 + i * (Math.PI * 2.0 / arcCount);
                        Vec3 off = rightVec.scale(Math.cos(ang) * 0.45).add(0.0, Math.sin(ang) * 0.45, 0.0);
                        Vec3 p = fistPos.add(off);
                        level.addParticle(i == 0 ? spark : chargeDust, p.x, p.y, p.z,
                                -off.x * 0.18, -off.y * 0.18, -off.z * 0.18);
                    }
                } else if (ms == 10 || ms == 9) {
                    Vec3 burstCenter = pos.add(fwd.scale(1.45)).add(0.0, fp ? 0.88 : 1.05, 0.0);
                    DustParticleOptions impactDust = new DustParticleOptions(packedColor, fp ? 0.72f : 1.85f);
                    int burstCount = fp ? 10 : 16;
                    for (int i = 0; i < burstCount; i++) {
                        double ang = i * (Math.PI * 2.0 / burstCount);
                        if (fp && Math.abs(Math.sin(ang)) < 0.35) {
                            continue;
                        }
                        double rise = (i % 3 - 1) * 0.16;
                        double dx = Math.cos(ang) * 0.38;
                        double dz = Math.sin(ang) * 0.38;
                        level.addParticle(i % 2 == 0 ? impactDust : spark,
                                burstCenter.x, burstCenter.y, burstCenter.z, dx, rise, dz);
                    }
                } else {
                    DustParticleOptions trailDust = new DustParticleOptions(packedColor, fp ? 0.60f : 1.25f);
                    level.addParticle(trailDust, fistPos.x + fwd.x * 0.7, fistPos.y, fistPos.z + fwd.z * 0.7,
                            fwd.x * 0.18, 0.02, fwd.z * 0.18);
                }
            }
            case TIME_STOP, ULTIMATE -> {
                Vec3 coreCenter = pos.add(0.0, 1.30, 0.0);
                if (ms > 10) {
                    DustParticleOptions pullDust = new DustParticleOptions(packedColor, 1.45f);
                    for (int i = 0; i < 8; i++) {
                        double ang = tickCount * 0.38 + i * (Math.PI * 2.0 / 8.0);
                        double r = 1.8 + (i % 2) * 0.85;
                        double sy = (random.nextDouble() - 0.3) * 1.4;
                        Vec3 spawn = coreCenter.add(Math.cos(ang) * r, sy, Math.sin(ang) * r);
                        Vec3 vel = coreCenter.subtract(spawn).scale(0.18);
                        level.addParticle(i % 3 == 0 ? ambientBurst : pullDust,
                                spawn.x, spawn.y, spawn.z, vel.x, vel.y, vel.z);
                    }
                } else if (ms == 10 || ms == 9) {
                    DustParticleOptions domeDust = new DustParticleOptions(packedColor, 1.90f);
                    for (int i = 0; i < 20; i++) {
                        double ang = i * (Math.PI * 2.0 / 20.0);
                        level.addParticle(i % 2 == 0 ? domeDust : spark,
                                coreCenter.x, coreCenter.y - 0.15, coreCenter.z,
                                Math.cos(ang) * 0.45, 0.05, Math.sin(ang) * 0.45);
                        if (i % 2 == 0) {
                            level.addParticle(ambientBurst,
                                    coreCenter.x, coreCenter.y, coreCenter.z,
                                    Math.cos(ang) * 0.30, 0.28, Math.sin(ang) * 0.30);
                        }
                    }
                }
            }
            case GRAB, SPECIAL3 -> {
                Vec3 focus = pos.add(fwd.scale(1.40)).add(0.0, fp ? 0.90 : 1.05, 0.0);
                Vec3 upVec = fwd.cross(rightVec).normalize();
                DustParticleOptions spiralDust = new DustParticleOptions(packedColor, fp ? 0.60f : 1.30f);
                for (int arm = 0; arm < 2; arm++) {
                    for (int step = 0; step < 3; step++) {
                        double ang = tickCount * 0.65 + arm * Math.PI + step * 0.7;
                        double r = (fp ? 0.98 : 0.78) - step * 0.14;
                        Vec3 radial = rightVec.scale(Math.cos(ang) * r).add(upVec.scale(Math.sin(ang) * r));
                        Vec3 p = focus.add(radial).add(fwd.scale((step - 1) * 0.25));
                        level.addParticle((!fp && arm == 0 && step == 0) ? ambientBurst : spiralDust,
                                p.x, p.y, p.z,
                                -radial.x * 0.14, -radial.y * 0.14, -radial.z * 0.14);
                    }
                }
            }
            case GRAB_HIT -> {
                if (ms > 8) {
                    Vec3 hoist = pos.add(fwd.scale(0.85)).add(0.0, 1.95, 0.0);
                    DustParticleOptions hoistDust = new DustParticleOptions(packedColor, 1.40f);
                    for (int i = 0; i < 4; i++) {
                        double ang = tickCount * 0.6 + i * (Math.PI * 0.5);
                        level.addParticle(hoistDust,
                                hoist.x + Math.cos(ang) * 0.55, hoist.y, hoist.z + Math.sin(ang) * 0.55,
                                0.0, -0.06, 0.0);
                    }
                } else if (ms == 8 || ms == 7) {
                    DustParticleOptions slamDust = new DustParticleOptions(packedColor, 1.85f);
                    for (int i = 0; i < 18; i++) {
                        double ang = i * (Math.PI * 2.0 / 18.0);
                        level.addParticle(i % 2 == 0 ? slamDust : spark,
                                pos.x + Math.cos(ang) * 0.4, pos.y + 0.25, pos.z + Math.sin(ang) * 0.4,
                                Math.cos(ang) * 0.42, 0.12, Math.sin(ang) * 0.42);
                    }
                }
            }
            default -> {
                DustParticleOptions slashDust = new DustParticleOptions(packedColor, fp ? 0.62f : 1.35f);
                for (int p = 0; p < 2; p++) {
                    double side = (p == 0 ? 1.0 : -1.0) * ((fp ? 0.85 : 0.35) + random.nextDouble() * 0.35);
                    double lift = (fp ? 0.55 : 0.75) + random.nextDouble() * (fp ? 0.45 : 0.90);
                    level.addParticle(slashDust,
                            pos.x + fwd.x * 0.95 + rightVec.x * side,
                            pos.y + lift,
                            pos.z + fwd.z * 0.95 + rightVec.z * side,
                            fwd.x * 0.20, 0.03, fwd.z * 0.20);
                }
                if (!fp && tickCount % 2 == 0) {
                    level.addParticle(ambientBurst,
                            pos.x + fwd.x * 1.15, pos.y + 1.05, pos.z + fwd.z * 1.15,
                            fwd.x * 0.12, 0.02, fwd.z * 0.12);
                }
            }
        }
    }

    private static Vec3 horizontalRight(final Vec3 fwd) {
        Vec3 r = new Vec3(-fwd.z, 0.0, fwd.x);
        if (r.lengthSqr() < 1.0E-4) {
            return new Vec3(1.0, 0.0, 0.0);
        }
        return r.normalize();
    }

    private static void spawnSkinSummonParticles(
            final Level level,
            final RandomSource random,
            final int tickCount,
            final int skin,
            final boolean customGlow,
            final int packedColor,
            final Vec3 pos) {
        final float progress = tickCount / 24.0f;
        switch (skin) {
            case 4 -> {
                double radius = 0.55 + tickCount * 0.13;
                int ringColor = customGlow ? packedColor : 0x07070D;
                DustParticleOptions darkWave = new DustParticleOptions(ringColor, 1.85f);
                for (int i = 0; i < 10; i++) {
                    double ang = (i * (Math.PI * 2.0 / 10.0)) + tickCount * 0.18;
                    double px = pos.x + Math.cos(ang) * radius;
                    double pz = pos.z + Math.sin(ang) * radius;
                    level.addParticle(darkWave, px, pos.y + 0.18 + (i % 2) * 0.22, pz,
                            Math.cos(ang) * 0.04, 0.02, Math.sin(ang) * 0.04);
                    if (i % 2 == 0) {
                        level.addParticle(ParticleTypes.LARGE_SMOKE, px, pos.y + 0.25, pz,
                                Math.cos(ang) * 0.05, 0.03, Math.sin(ang) * 0.05);
                    }
                    if (tickCount % 3 == 0) {
                        level.addParticle(ParticleTypes.SQUID_INK, px * 0.3 + pos.x * 0.7, pos.y + 0.4 + random.nextDouble(), pz * 0.3 + pos.z * 0.7,
                                0.0, 0.03, 0.0);
                    }
                }
                if (tickCount == 2 || tickCount == 10) {
                    int glint = customGlow ? packedColor : 0xDCE6FF;
                    DustParticleOptions silverFlash = new DustParticleOptions(glint, 1.6f);
                    for (int i = 0; i < 12; i++) {
                        double ang = i * (Math.PI * 2.0 / 12.0);
                        level.addParticle(silverFlash,
                                pos.x + Math.cos(ang) * 1.15, pos.y + 1.1, pos.z + Math.sin(ang) * 1.15,
                                0.0, 0.06, 0.0);
                    }
                }
            }
            case 5 -> {
                int goldColor = customGlow ? packedColor : 0xFFD94A;
                int whiteColor = customGlow ? packedColor : 0xFFFDF2;
                DustParticleOptions goldDust = new DustParticleOptions(goldColor, 1.65f);
                DustParticleOptions whiteDust = new DustParticleOptions(whiteColor, 1.45f);
                for (int yStep = 0; yStep < 4; yStep++) {
                    double h = (yStep * 0.9) + (progress * 1.2);
                    double ang = (tickCount * 0.45) + (yStep * 1.1);
                    level.addParticle(ParticleTypes.END_ROD,
                            pos.x + Math.cos(ang) * 0.55, pos.y + 0.2 + h, pos.z + Math.sin(ang) * 0.55,
                            0.0, 0.07, 0.0);
                    level.addParticle(yStep % 2 == 0 ? goldDust : whiteDust,
                            pos.x - Math.cos(ang) * 0.75, pos.y + 0.15 + h, pos.z - Math.sin(ang) * 0.75,
                            0.0, 0.05, 0.0);
                }
                for (int i = 0; i < 8; i++) {
                    double ang = i * (Math.PI * 2.0 / 8.0) + tickCount * 0.2;
                    double r = 0.7 + Math.sin(progress * Math.PI) * 0.9;
                    level.addParticle(goldDust, pos.x + Math.cos(ang) * r, pos.y + 0.18, pos.z + Math.sin(ang) * r, 0.0, 0.04, 0.0);
                    level.addParticle(whiteDust, pos.x + Math.cos(ang) * (r * 0.65), pos.y + 2.55, pos.z + Math.sin(ang) * (r * 0.65), 0.0, 0.02, 0.0);
                }
                if (tickCount == 2 || tickCount == 8) {
                    for (int i = 0; i < 10; i++) {
                        double ang = i * (Math.PI * 2.0 / 10.0);
                        level.addParticle(ParticleTypes.TOTEM_OF_UNDYING,
                                pos.x + Math.cos(ang) * 0.85, pos.y + 1.2, pos.z + Math.sin(ang) * 0.85,
                                Math.cos(ang) * 0.12, 0.15, Math.sin(ang) * 0.12);
                    }
                }
            }
            case 1 -> {
                DustParticleOptions crimsonDust = new DustParticleOptions(packedColor, 1.5f);
                for (int i = 0; i < 6; i++) {
                    double ang = (i * (Math.PI * 2.0 / 6.0)) + tickCount * 0.3;
                    double r = 0.6 + progress * 1.0;
                    level.addParticle(crimsonDust, pos.x + Math.cos(ang) * r, pos.y + 0.35 + (i % 3) * 0.55, pos.z + Math.sin(ang) * r,
                            0.0, 0.04, 0.0);
                    if (i % 2 == 0) {
                        level.addParticle(ParticleTypes.FLAME, pos.x + Math.cos(ang) * r, pos.y + 0.25, pos.z + Math.sin(ang) * r,
                                Math.cos(ang) * 0.03, 0.05, Math.sin(ang) * 0.03);
                    }
                }
            }
            case 2 -> {
                DustParticleOptions cyanDust = new DustParticleOptions(packedColor, 1.45f);
                for (int i = 0; i < 6; i++) {
                    double ang = (i * (Math.PI * 2.0 / 6.0)) - tickCount * 0.35;
                    double r = 0.5 + progress * 1.1;
                    level.addParticle(cyanDust, pos.x + Math.cos(ang) * r, pos.y + 0.4 + progress * 1.6, pos.z + Math.sin(ang) * r,
                            0.0, 0.03, 0.0);
                    if (i % 2 == 0) {
                        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.x + Math.cos(ang) * 0.8, pos.y + 0.3, pos.z + Math.sin(ang) * 0.8,
                                0.0, 0.05, 0.0);
                    }
                }
            }
            case 3 -> {
                DustParticleOptions goldDust = new DustParticleOptions(packedColor, 1.55f);
                for (int i = 0; i < 4; i++) {
                    double ang = (i * (Math.PI / 2.0)) + tickCount * 0.15;
                    level.addParticle(goldDust, pos.x + Math.cos(ang) * 0.95, pos.y + progress * 2.4, pos.z + Math.sin(ang) * 0.95,
                            0.0, 0.05, 0.0);
                    level.addParticle(ParticleTypes.ENCHANT, pos.x + Math.cos(ang) * 1.0, pos.y + 0.4 + progress * 1.8, pos.z + Math.sin(ang) * 1.0,
                            0.0, 0.08, 0.0);
                }
            }
            default -> {
                DustParticleOptions violetDust = new DustParticleOptions(packedColor, 1.45f);
                for (int i = 0; i < 6; i++) {
                    double ang = (i * (Math.PI / 3.0)) + tickCount * 0.35;
                    double r = 0.65 + (1.0 - progress) * 0.7;
                    level.addParticle(violetDust, pos.x + Math.cos(ang) * r, pos.y + 0.25 + progress * 2.0, pos.z + Math.sin(ang) * r,
                            0.0, 0.04, 0.0);
                    if (i % 2 == 0) {
                        level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.x + Math.cos(ang) * 1.1, pos.y + 0.2, pos.z + Math.sin(ang) * 1.1,
                                0.0, 0.06, 0.0);
                    }
                }
            }
        }
    }

    private static float clamp01(final float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }
}
