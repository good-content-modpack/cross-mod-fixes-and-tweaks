package com.goodcontent.crossmodfixes.compat;

import com.AdamNew.dynamicwaters.Config;
import com.AdamNew.dynamicwaters.HydrologyManager;
import com.AdamNew.dynamicwaters.SeasonsCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

import java.util.Set;

public final class WaterWheelCurrent {
    // Create persists and syncs the signed score, but clamps it to its sign for RPM.
    public static final int NORMAL = 16;
    private static final int MAX = 2 * NORMAL;

    private WaterWheelCurrent() {}

    public static int sample(Level level, BlockPos center, Direction.Axis axis, Set<BlockPos> offsets, int previous) {
        if (!ModList.get().isLoaded("dynamicwaters")) return 0;
        Vec3 axle = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, axis).getNormal());
        double net = 0;
        int wet = 0;
        for (BlockPos offset : offsets) {
            BlockPos pos = center.offset(offset);
            if (!level.hasChunkAt(pos) || !level.getFluidState(pos).is(FluidTags.WATER)) continue;
            // The provider casts coordinates to int for override lookups; use exact block coordinates
            // so negative positions don't sample the adjacent column (or an unloaded chunk).
            Vec3 flow = HydrologyManager.getRiverFlow(pos.getX(), pos.getY(), pos.getZ(), level);
            double drive = torque(axle, Vec3.atLowerCornerOf(offset), flow);
            net += drive;
            wet++;
        }
        // All wet paddles contribute to the denominator, including slack contact.
        // Crossing zero torque must not abruptly halve the result of the other paddles.
        return wet == 0 ? 0 : averageScore(net, wet, weather(level, center), previous);
    }

    static int averageScore(double net, int wet, double weather, int previous) {
        return wet == 0 ? 0 : score(net / wet * weather, previous);
    }

    public static double torque(Vec3 axle, Vec3 radius, Vec3 flow) {
        return axle.cross(radius.normalize()).dot(flow);
    }

    public static int score(double drive, int previous) {
        if (!Double.isFinite(drive)) return 0;
        double target = Math.min(MAX, Math.abs(drive) * NORMAL);
        if (target < 0.5) return 0;
        int sign = drive < 0 ? -1 : 1;
        // Deadband around each step filters current wobble without coasting after loss or reversal.
        if (Integer.signum(previous) == sign && Math.abs(target - Math.abs(previous)) < 0.8) return previous;
        return sign * (int) Math.round(target);
    }

    // Dynamic Waters 14.1 applies weather to entity speeds, not to getRiverFlow itself.
    private static double weather(Level level, BlockPos pos) {
        double rain = level.getRainLevel(1);
        Boolean local = SeasonsCompat.raining(level, pos);
        if (local != null) {
            if (!local) return 1;
            if (rain <= 0) rain = 1;
        } else if (rain <= 0 || level.getBiome(pos).value().getPrecipitationAt(pos) != Biome.Precipitation.RAIN) {
            return 1;
        }
        return weatherFactor(rain, level.getThunderLevel(1), Config.RAIN_CURRENT_BOOST.get(), Config.STORM_CURRENT_BOOST.get());
    }

    static double weatherFactor(double rain, double thunder, double rainBoost, double stormBoost) {
        return 1 + rain * (rainBoost + thunder * (stormBoost - rainBoost));
    }
}
