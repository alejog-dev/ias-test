package org.ias.application.service;

public final class GmfCalculator {

    private static final long PER_THOUSAND = 4;

    private GmfCalculator() {
    }

    // 4 per thousand of the amount in whole pesos, rounded half up.
    public static long calculate(long amount) {
        return (amount * PER_THOUSAND + 500) / 1000;
    }
}
