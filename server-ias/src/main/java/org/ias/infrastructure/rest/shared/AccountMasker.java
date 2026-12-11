package org.ias.infrastructure.rest.shared;

public final class AccountMasker {

    private static final int VISIBLE_DIGITS = 4;
    private static final String MASK = "XXXXXX";

    private AccountMasker() {
    }

    public static String mask(String accountNumber) {
        if (accountNumber == null || accountNumber.length() < VISIBLE_DIGITS) {
            return MASK;
        }
        return MASK + accountNumber.substring(accountNumber.length() - VISIBLE_DIGITS);
    }
}
