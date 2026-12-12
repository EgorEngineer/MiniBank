package com.minibank.controllers;

import com.minibank.service.TransferService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(@RequestBody TransferRequest request) {
        TransferService.TransferResult result = transferService.transfer(
                request.fromAccountId(), request.toAccountId(), request.amount());
        return ResponseEntity.ok(TransferResponse.from(result));
    }

    public record TransferRequest(Long fromAccountId, Long toAccountId, BigDecimal amount) {
    }

    public record TransferResponse(String message, boolean largeTransfer, BigDecimal largeTransferThreshold) {

        public static TransferResponse from(TransferService.TransferResult result) {
            String message = result.largeTransfer()
                    ? "Transfer completed successfully (large transfer)"
                    : "Transfer completed successfully";
            return new TransferResponse(message, result.largeTransfer(), result.largeTransferThreshold());
        }
    }
}
