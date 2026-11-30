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
    public ResponseEntity<SuccessResponse> transfer(@RequestBody TransferRequest request) {
        transferService.transfer(request.fromAccountId(), request.toAccountId(), request.amount());
        return ResponseEntity.ok(new SuccessResponse("Transfer completed successfully"));
    }

    public record TransferRequest(Long fromAccountId, Long toAccountId, BigDecimal amount) {
    }

    public record SuccessResponse(String message) {
    }
}
