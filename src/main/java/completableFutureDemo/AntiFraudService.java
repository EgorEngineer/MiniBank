package completableFutureDemo;

import java.math.BigDecimal;

public class AntiFraudService {

    private static final long DELAY_MS = 900;

    public FraudCheckResult checkTransfer(String clientId, BigDecimal amount) {
        sleep(DELAY_MS);
        return new FraudCheckResult(
                false,
                12,
                "Подозрительных признаков не найдено");
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Антифрод проверка прервана", e);
        }
    }

    public record FraudCheckResult(boolean suspicious, int riskScore, String verdict) {
    }
}
