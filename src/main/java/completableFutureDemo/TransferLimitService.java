package completableFutureDemo;

import java.math.BigDecimal;

public class TransferLimitService {

    private static final long SIMULATED_DELAY_MS = 700;
    private static final BigDecimal DAILY_LIMIT = new BigDecimal("200000.00");

    public LimitCheckResult checkLimit(String clientId, BigDecimal amount) {
        sleep(SIMULATED_DELAY_MS);
        boolean allowed = amount.compareTo(DAILY_LIMIT) <= 0;
        BigDecimal remainingLimit = allowed ? DAILY_LIMIT.subtract(amount) : DAILY_LIMIT;
        return new LimitCheckResult(allowed, remainingLimit);
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Проверка лимитов прервана", e);
        }
    }

    public record LimitCheckResult(boolean allowed, BigDecimal remainingLimit) {
    }
}
