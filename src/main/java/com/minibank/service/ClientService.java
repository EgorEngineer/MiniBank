package com.minibank.service;

import com.minibank.Account;
import com.minibank.Client;
import com.minibank.exception.ClientNotFoundException;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClientService {

    private final ClientRepository clientRepository;
    private final AccountRepository accountRepository;

    public ClientService(ClientRepository clientRepository, AccountRepository accountRepository) {
        this.clientRepository = clientRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional
    public Client registerClient(String name, String email) {
        Client client = new Client(name, email);
        return clientRepository.save(client);
    }

    @Transactional(readOnly = true)
    public Client getClient(Long clientId) {
        return clientRepository.findById(clientId)
                .orElseThrow(() -> new ClientNotFoundException(clientId));
    }

    @Transactional(readOnly = true)
    public List<Client> getAllClientsWithAccounts() {
        return clientRepository.findAllWithAccounts();
    }

    @Transactional(readOnly = true)
    public Client getClientWithAccounts(Long clientId) {
        return clientRepository.findClientWithAccounts(clientId)
                .orElseThrow(() -> new ClientNotFoundException(clientId));
    }

    @Transactional(readOnly = true)
    public long countAccountsInDb(Long clientId) {
        return accountRepository.countByClient_Id(clientId);
    }

    @Transactional(readOnly = true)
    public List<Account> getAccountsForClient(Long clientId) {
        return accountRepository.findByClient_IdOrderByIdAsc(clientId);
    }
}
