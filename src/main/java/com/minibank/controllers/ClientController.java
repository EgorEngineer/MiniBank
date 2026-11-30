package com.minibank.controllers;

import com.minibank.Account;
import com.minibank.Client;
import com.minibank.service.ClientService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/clients")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @PostMapping
    public ResponseEntity<ClientResponse> registerClient(@RequestBody ClientRequest request) {
        if (request.name() == null || request.name().isBlank()
                || request.email() == null || request.email().isBlank()) {
            throw new IllegalArgumentException("Name and email are required");
        }

        Client client = clientService.registerClient(request.name(), request.email());
        return ResponseEntity.ok(ClientResponse.from(client));
    }

    @GetMapping("/{clientId}")
    public ResponseEntity<ClientWithAccountsResponse> getClient(@PathVariable Long clientId) {
        Client client = clientService.getClientWithAccounts(clientId);
        return ResponseEntity.ok(ClientWithAccountsResponse.from(client));
    }

    @GetMapping
    public List<ClientWithAccountsResponse> getAllClients() {
        return clientService.getAllClientsWithAccounts().stream()
                .map(ClientWithAccountsResponse::from)
                .toList();
    }

    @GetMapping("/{clientId}/accounts")
    public List<AccountResponse> getClientAccounts(@PathVariable Long clientId) {
        return clientService.getAccountsForClient(clientId).stream()
                .map(AccountResponse::from)
                .toList();
    }

    public record ClientRequest(String name, String email) {
    }

    public record ClientResponse(Long id, String name, String email) {

        public static ClientResponse from(Client client) {
            return new ClientResponse(client.getId(), client.getName(), client.getEmail());
        }
    }

    public record AccountResponse(Long id, String accountNumber, BigDecimal balance) {

        public static AccountResponse from(Account account) {
            return new AccountResponse(account.getId(), account.getAccountNumber(), account.getBalance());
        }
    }

    public record ClientWithAccountsResponse(
            Long id,
            String name,
            String email,
            List<AccountResponse> accounts) {

        public static ClientWithAccountsResponse from(Client client) {
            List<AccountResponse> accounts = client.getAccounts().stream()
                    .map(AccountResponse::from)
                    .toList();
            return new ClientWithAccountsResponse(
                    client.getId(),
                    client.getName(),
                    client.getEmail(),
                    accounts
            );
        }
    }
}
