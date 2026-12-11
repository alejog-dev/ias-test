package org.ias.infrastructure.rest.shared.validation;

public final class ValidationPatterns {

    public static final String ACCOUNT_NUMBER = "^\\d{10}$";
    public static final String DESCRIPTION = "^[A-Za-z0-9áéíóúÁÉÍÓÚñÑüÜ .,\\-]*$";
    public static final String IDEMPOTENCY_KEY = "^[A-Za-z0-9_\\-]{1,64}$";

    public static final long MIN_AMOUNT = 1_000;
    public static final long MAX_AMOUNT = 3_000_000;
    public static final int MAX_DESCRIPTION_LENGTH = 40;
    public static final int MAX_PAGE_SIZE = 50;

    private ValidationPatterns() {
    }
}
