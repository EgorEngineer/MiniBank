package com.minibank.controllers;

import com.minibank.Account;
import com.minibank.service.AccountService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> openAccount(@RequestBody AccountRequest request) {
        if (request.clientId() == null || request.clientId() <= 0
                || request.accountNumber() == null || request.accountNumber().isBlank()) {
            throw new IllegalArgumentException("Invalid request data");
        }

        Account account = accountService.openAccount(request.clientId(), request.accountNumber());
        return ResponseEntity.ok(AccountResponse.from(account));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable Long accountId) {
        Account account = accountService.getAccount(accountId);
        return ResponseEntity.ok(AccountResponse.from(account));
    }

    @GetMapping
    public List<AccountResponse> getAccountsByClient(@RequestParam Long clientId) {
        return accountService.getAccountsByClientId(clientId).stream()
                .map(AccountResponse::from)
                .toList();
    }

    public record AccountRequest(Long clientId, String accountNumber) {
    }

    public record AccountResponse(Long id, Long clientId, String accountNumber, BigDecimal balance) {

        public static AccountResponse from(Account account) {
            return new AccountResponse(
                    account.getId(),
                    account.getClientId(),
                    account.getAccountNumber(),
                    account.getBalance()
            );
        }
    }
}
