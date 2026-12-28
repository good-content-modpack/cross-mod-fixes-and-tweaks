package com.goodcontent.crossmodfixes.compat.ae2;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/** Server-thread transaction. The caller supplies the cost in Source per returned unit. */
public final class SourcePayment {
    private SourcePayment() {}
    public static final double FE_PER_SOURCE = 32;

    public interface Account {
        double available();
        double reserve(double requested);
        void settle(double reserved, double spent);
    }

    private record Hold(Account account, double amount) {}

    public static double capLocalDraw(double request, DoubleUnaryOperator simulate) {
        if (!(request > 0) || !Double.isFinite(request)) return 0;
        double available = simulate.applyAsDouble(request);
        return available > 0 && Double.isFinite(available) ? Math.min(request, available) : 0;
    }

    public static double draw(double request, double rate, boolean simulate, Iterable<Account> supply,
                              DoubleUnaryOperator extract) {
        if (!(request > 0 && rate > 0 && Double.isFinite(rate))) return 0;
        double price = request * rate;
        if (!(price > 0 && Double.isFinite(price))) return 0;
        double budget = 0;
        for (Account account : supply) {
            double amount = account.available();
            if (amount > 0 && Double.isFinite(amount)) budget = Math.min(price, budget + amount);
            if (budget >= price) break;
        }
        if (!(budget > 0)) return 0;
        double limit = budget >= price ? request : Math.min(request, budget / rate);
        if (simulate) return boundedOutput(extract.applyAsDouble(limit), limit);

        List<Hold> holds = new ArrayList<>();
        double reserved = 0, spent = 0;
        try {
            for (Account account : supply) {
                double amount = account.reserve(budget - reserved);
                if (amount > 0 && Double.isFinite(amount)) {
                    holds.add(new Hold(account, amount));
                    reserved += amount;
                }
                if (reserved >= budget) break;
            }
            if (reserved < budget) return 0;
            double result = boundedOutput(extract.applyAsDouble(limit), limit);
            spent = Math.min(budget, result * rate);
            return result;
        } finally {
            for (Hold hold : holds) {
                double used = Math.min(hold.amount, spent);
                hold.account.settle(hold.amount, used);
                spent -= used;
            }
        }
    }

    private static double boundedOutput(double result, double limit) {
        if (!(result > 0 && Double.isFinite(result))) return 0;
        return Math.min(result, limit);
    }
}
