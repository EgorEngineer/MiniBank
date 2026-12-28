package completableFutureDemo;

import completableFutureDemo.AntiFraudService.FraudCheckResult;
import completableFutureDemo.ClientVerificationService.ClientCheckResult;
import completableFutureDemo.TransferLimitService.LimitCheckResult;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class CompletableFutureTransferDemo {

    private static final String CLIENT_ID = "CLIENT-123";
    private static final BigDecimal AMOUNT = new BigDecimal("75000.00");

    private final ClientVerificationService clientVerificationService = new ClientVerificationService();
    private final AntiFraudService antiFraudService = new AntiFraudService();
    private final TransferLimitService transferLimitService = new TransferLimitService();

    public static void main(String[] args) {
        new CompletableFutureTransferDemo().run();
    }

    private void run() {
        Measurement sequential = measureSequential();
        printSection("Последовательный вызов", sequential);

        Measurement thenCombine;
        Measurement allOf;
        try (ExecutorService executor = Executors.newFixedThreadPool(3, Thread.ofPlatform().name("external-service-", 0).factory())) {
            thenCombine = measureThenCombine(executor);
            allOf = measureAllOf(executor);
        }

        printSection("Параллельный вызов (thenCombine)", thenCombine);
        printSection("Параллельный вызов (allOf)", allOf);

        System.out.printf("Ускорение thenCombine относительно последовательного вызова: x%.2f%n",
                (double) sequential.elapsedMs() / thenCombine.elapsedMs());
        System.out.printf("Ускорение allOf относительно последовательного вызова: x%.2f%n",
                (double) sequential.elapsedMs() / allOf.elapsedMs());
    }

    private Measurement measureSequential() {
        long start = System.nanoTime();
        ClientCheckResult client = clientVerificationService.checkClient(CLIENT_ID);
        FraudCheckResult fraud = antiFraudService.checkTransfer(CLIENT_ID, AMOUNT);
        LimitCheckResult limit = transferLimitService.checkLimit(CLIENT_ID, AMOUNT);
        TransferDecision decision = decide(client, fraud, limit);

        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        return new Measurement(decision, elapsedMs);
    }

    private Measurement measureThenCombine(ExecutorService executor) {
        long start = System.nanoTime();

        CompletableFuture<ClientCheckResult> clientFuture = CompletableFuture.supplyAsync(
                () -> clientVerificationService.checkClient(CLIENT_ID), executor);
        CompletableFuture<FraudCheckResult> fraudFuture = CompletableFuture.supplyAsync(
                () -> antiFraudService.checkTransfer(CLIENT_ID, AMOUNT), executor);
        CompletableFuture<LimitCheckResult> limitFuture = CompletableFuture.supplyAsync(
                () -> transferLimitService.checkLimit(CLIENT_ID, AMOUNT), executor);

        CompletableFuture<TransferDecision> decisionFuture = clientFuture
                .thenCombine(fraudFuture, PartialDecision::new)
                .thenCombine(limitFuture, (partial, limit) -> decide(partial.client(), partial.fraud(), limit));

        TransferDecision decision = decisionFuture.join();
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        return new Measurement(decision, elapsedMs);
    }

    private Measurement measureAllOf(ExecutorService executor) {
        long start = System.nanoTime();

        CompletableFuture<ClientCheckResult> clientFuture = CompletableFuture.supplyAsync(
                () -> clientVerificationService.checkClient(CLIENT_ID), executor);
        CompletableFuture<FraudCheckResult> fraudFuture = CompletableFuture.supplyAsync(
                () -> antiFraudService.checkTransfer(CLIENT_ID, AMOUNT), executor);
        CompletableFuture<LimitCheckResult> limitFuture = CompletableFuture.supplyAsync(
                () -> transferLimitService.checkLimit(CLIENT_ID, AMOUNT), executor);

        CompletableFuture.allOf(clientFuture, fraudFuture, limitFuture).join();

        TransferDecision decision = decide(clientFuture.join(), fraudFuture.join(), limitFuture.join());
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        return new Measurement(decision, elapsedMs);
    }

    private TransferDecision decide(ClientCheckResult client, FraudCheckResult fraud, LimitCheckResult limit) {
        List<String> violations = new ArrayList<>();
        if (!client.verified()) {
            violations.add("Клиент не прошёл проверку");
        }
        if (fraud.suspicious()) {
            violations.add("Антифрод выявил подозрительную операцию");
        }
        if (!limit.allowed()) {
            violations.add("Превышен лимит суммы перевода");
        }

        boolean allowed = violations.isEmpty();
        String message = allowed ? "Перевод разрешён" : "Перевод отклонён: " + String.join("; ", violations);
        return new TransferDecision(allowed, message, client, fraud, limit);
    }

    private void printSection(String title, Measurement measurement) {
        TransferDecision decision = measurement.decision();
        System.out.printf("Проверка клиента: %s — %s%n",
                decision.clientCheck().verified() ? "OK" : "ОТКАЗ",
                decision.clientCheck().details());
        System.out.printf("Антифрод: %s ",
                decision.fraudCheck().suspicious() ? "ПОДОЗРИТЕЛЬНАЯ ОПЕРАЦИЯ" : "ПОДОЗРЕНИЙ НЕТ",
                decision.fraudCheck().riskScore(),
                decision.fraudCheck().verdict());
        System.out.printf("%nПроверка лимитов: %s — остаток лимита %s RUB%n",
                decision.limitCheck().allowed() ? "OK" : "ОТКАЗ",
                decision.limitCheck().remainingLimit().toPlainString());
        System.out.printf("Решение: %s%n", decision.message());
        System.out.printf("Время выполнения: %d мс%n%n", measurement.elapsedMs());
    }

    private record PartialDecision(ClientCheckResult client, FraudCheckResult fraud) {
    }

    public record TransferDecision(
            boolean allowed,
            String message,
            ClientCheckResult clientCheck,
            FraudCheckResult fraudCheck,
            LimitCheckResult limitCheck) {
    }

    private record Measurement(TransferDecision decision, long elapsedMs) {
    }
}
