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

    public static double draw(double request, double rate, boolean simulate, Iterable<Account> supply,
                              DoubleUnaryOperator extract) {
        if (!(request > 0 && rate > 0 && Double.isFinite(rate))) return 0;
        double price = request * rate;
        if (!(price > 0)) return 0;
        double available = 0;
        for (Account account : supply) {
            available += account.available();
            if (available >= price) break;
        }
        if (!(available > 0)) return 0;
        double limit = available >= price ? request : available / rate;
        if (simulate) return extract.applyAsDouble(limit);

        List<Hold> holds = new ArrayList<>();
        double reserved = 0, spent = 0;
        try {
            double budget = Math.min(price, available);
            for (Account account : supply) {
                double amount = account.reserve(budget - reserved);
                if (amount > 0) {
                    holds.add(new Hold(account, amount));
                    reserved += amount;
                }
                if (reserved >= budget) break;
            }
            if (reserved < budget) return 0;
            double result = extract.applyAsDouble(limit);
            spent = result * rate;
            return result;
        } finally {
            for (Hold hold : holds) {
                double used = Math.min(hold.amount, spent);
                hold.account.settle(hold.amount, used);
                spent -= used;
            }
        }
    }
}
