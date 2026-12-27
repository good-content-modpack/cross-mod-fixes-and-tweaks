package com.goodcontent.crossmodfixes.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.config.PowerUnits;
import appeng.api.networking.IGridNode;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.blockentity.networking.EnergyAcceptorBlockEntity;
import appeng.parts.networking.EnergyAcceptorPart;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/** One index per logical grid. Credit belongs to a physical endpoint, never a grid copy. */
public final class SourcePorts {
    private static final String KEY = "cross_mod_fixes:prepaid_source";
    private final Map<IGridNode, Port> ports = new IdentityHashMap<>();

    public interface Network {
        SourcePorts gc$ports();
        double gc$draw(double amount, Actionable action, double multiplier, DoubleUnaryOperator extract);
    }

    public void add(IGridNode node) {
        Object owner = node.getOwner();
        if (owner instanceof EnergyAcceptorPart part) {
            ports.put(node, new Port(node.getLevel(), part.getHost().getBlockEntity(), KEY + "_" + part.getSide().getName()));
        } else if (owner instanceof ControllerBlockEntity || owner instanceof EnergyAcceptorBlockEntity) {
            ports.put(node, new Port(node.getLevel(), (BlockEntity) owner, KEY));
        }
    }

    public void remove(IGridNode node) { ports.remove(node); }

    public static double draw(Iterable<? extends Network> grids, double amount, Actionable action,
                              double multiplier, double idleAE, DoubleUnaryOperator extract) {
        double rate = PowerUnits.AE.convertTo(PowerUnits.FE, multiplier) / SourcePayment.FE_PER_SOURCE;
        double idle = PowerUnits.AE.convertTo(PowerUnits.FE, idleAE) / SourcePayment.FE_PER_SOURCE;
        double needed = amount * rate + idle;
        if (!(amount > 0 && rate > 0)) return 0;
        List<SourcePayment.Account> supply = new ArrayList<>();
        double funds = 0;
        credit: for (Network grid : grids) {
            for (Port port : grid.gc$ports().ports.values()) {
                double balance = port.available();
                if (balance <= 0 || !port.live()) continue;
                supply.add(port);
                funds += balance;
                if (funds >= needed) break credit;
            }
        }
        if (funds < needed) {
            // A loaded tile has a unique identity even across dimensions. Don't cache it across draws.
            Map<SourceJarTile, Boolean> seen = new IdentityHashMap<>();
            search: for (Network grid : grids) {
                for (Port port : grid.gc$ports().ports.values()) {
                    if (!port.live()) continue;
                    for (BlockPos pos : port.faces) {
                        if (!port.level.hasChunkAt(pos)) continue;
                        BlockEntity tile = port.level.getBlockEntity(pos);
                        if (tile == null || tile.isRemoved() || tile.getClass() != SourceJarTile.class) continue;
                        SourceJarTile jar = (SourceJarTile) tile;
                        if (seen.put(jar, true) != null) continue;
                        int balance = jar.getSource();
                        if (balance <= 0) continue;
                        supply.add(new Jar(port, jar));
                        funds += balance;
                        if (funds >= needed) break search;
                    }
                }
            }
        }
        if (funds <= idle) return 0;
        if (funds < needed) amount = (funds - idle) / rate;
        return SourcePayment.draw(amount, rate, action == Actionable.SIMULATE, supply, extract);
    }

    private static final class Port implements SourcePayment.Account {
        final ServerLevel level;
        final BlockEntity host;
        final List<BlockPos> faces = new ArrayList<>(6);
        final String key;

        Port(ServerLevel level, BlockEntity host, String key) {
            this.level = level;
            this.host = host;
            for (Direction direction : Direction.values()) faces.add(host.getBlockPos().relative(direction));
            this.key = key;
        }

        boolean live() {
            return !host.isRemoved() && level.hasChunkAt(host.getBlockPos()) && level.getBlockEntity(host.getBlockPos()) == host;
        }
        // AE2 can destroy the grid node before the final chunk save, omitting its proxy
        // entirely. ForgeData survives teardown and the face key separates cable parts.
        public double available() {
            return usableCredit(host.getPersistentData().getDouble(key));
        }
        void store(double value) {
            if (value > 0) host.getPersistentData().putDouble(key, value);
            else host.getPersistentData().remove(key);
            host.setChanged();
        }
        public double reserve(double requested) {
            double credit = available();
            double held = Math.min(credit, requested);
            if (held > 0) store(credit - held);
            return held;
        }
        public void settle(double reserved, double spent) {
            if (reserved > spent) store(available() + (reserved - spent));
        }
    }

    static double usableCredit(double credit) {
        // Reentrant settlement can sum sub-unit refunds past one unit. The
        // persisted balance is prepaid regardless of how many refunds it contains.
        return credit > 0 && Double.isFinite(credit) ? credit : 0;
    }

    private record Jar(Port port, SourceJarTile jar) implements SourcePayment.Account {
        public double available() { return jar.getSource(); }
        public double reserve(double requested) {
            int before = jar.getSource();
            jar.removeSource(Math.min(before, (int) Math.ceil(requested)));
            return before - jar.getSource(); // Ars returns the remaining amount, not the debit.
        }
        public void settle(double reserved, double spent) {
            int whole = (int) Math.ceil(spent);
            if (reserved > whole) jar.addSource((int) reserved - whole);
            if (whole > spent) {
                port.store(port.available() + (whole - spent));
            }
        }
    }
}
