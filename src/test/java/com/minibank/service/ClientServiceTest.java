package com.minibank.service;

import com.minibank.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClientServiceTest {

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private AccountRepository accountRepository;

    private ClientService clientService;

    @BeforeEach
    void setUp() {
        clientService = new ClientService(clientRepository, accountRepository);
    }

    @Test
    void clientServiceInteractsOnlyWithRepositories() {
        Client client = new Client("Ivan", "ivan@example.com");
        when(clientRepository.save(any(Client.class))).thenReturn(client);
        when(accountRepository.countByClientId(1L)).thenReturn(3L);

        clientService.registerClient("Ivan", "ivan@example.com");
        clientService.countAccountsInDb(1L);

        verify(clientRepository).save(any(Client.class));
        verify(accountRepository).countByClientId(1L);
        verifyNoMoreInteractions(clientRepository, accountRepository);
    }
}
