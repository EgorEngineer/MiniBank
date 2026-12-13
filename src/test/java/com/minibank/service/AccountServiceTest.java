package com.minibank.service;

import com.minibank.Account;
import com.minibank.Client;
import com.minibank.exception.ClientNotFoundException;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private ClientRepository clientRepository;

    private AccountService accountService;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(accountRepository, clientRepository);
    }

    @Test
    void openAccountWithoutClient() {
        when(clientRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.openAccount(42L, "ACC-42"))
                .isInstanceOf(ClientNotFoundException.class);

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void openAccountForExistingClient() {
        Client client = new Client("Ivan", "ivan@example.com");
        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Account account = accountService.openAccount(1L, "Account-1");

        assertThat(account.getClient()).isSameAs(client);
        assertThat(account.getAccountNumber()).isEqualTo("Account-1");
        verify(accountRepository).save(account);
    }
}
