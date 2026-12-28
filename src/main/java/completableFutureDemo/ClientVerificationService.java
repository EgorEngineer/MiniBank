package completableFutureDemo;

public class ClientVerificationService {

    private static final long DELAY_MS = 1200;

    public ClientCheckResult checkClient(String clientId) {
        sleep(DELAY_MS);
        return new ClientCheckResult(
                clientId,
                true,
                "Документы действительны, счёт активен");
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Проверка клиента прервана", e);
        }
    }

    public record ClientCheckResult(String clientId, boolean verified, String details) {
    }
}
