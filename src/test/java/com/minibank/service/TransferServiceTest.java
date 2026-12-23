package com.minibank.service;

import com.minibank.Account;
import com.minibank.Client;
import com.minibank.Transaction;
import com.minibank.config.MinibankProperties;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.kafka.TransferEvent;
import com.minibank.kafka.TransferEventProducer;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransferEventProducer eventProducer;

    private TransferService transferService;

    @BeforeEach
    void setUp() {
        MinibankProperties properties = new MinibankProperties(new BigDecimal("100000"));
        transferService = new TransferService(accountRepository, transactionRepository, properties, eventProducer);
    }

    private static Account account(String accountNumber, String balance) {
        Account account = new Account(new Client("Test", "test@example.com"), accountNumber);
        account.setBalance(new BigDecimal(balance));
        return account;
    }

    @Test
    void successfulTransferMovesFunds() {
        Account from = account("Account-1", "500");
        Account to = account("Account-2", "100");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(from));
        when(accountRepository.findById(2L)).thenReturn(Optional.of(to));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransferService.TransferResult result =
                transferService.transfer(1L, 2L, new BigDecimal("200"));

        assertThat(result.amount()).isEqualByComparingTo("200");
        assertThat(result.largeTransfer()).isFalse();
        assertThat(result.largeTransferThreshold()).isEqualByComparingTo("100000");
        assertThat(from.getBalance()).isEqualByComparingTo("300");
        assertThat(to.getBalance()).isEqualByComparingTo("300");

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(2)).save(captor.capture());
        List<Transaction> saved = captor.getAllValues();
        assertThat(saved).extracting(Transaction::getType)
                .containsExactly("TRANSFER_OUT", "TRANSFER_IN");
        assertThat(saved.get(0).getAmount()).isEqualByComparingTo("-200");
        assertThat(saved.get(1).getAmount()).isEqualByComparingTo("200");

        ArgumentCaptor<TransferEvent> eventCaptor = ArgumentCaptor.forClass(TransferEvent.class);
        verify(eventProducer).publish(eventCaptor.capture());
        TransferEvent event = eventCaptor.getValue();
        assertThat(event.eventId()).isNotBlank();
        assertThat(event.fromAccountId()).isEqualTo(1L);
        assertThat(event.toAccountId()).isEqualTo(2L);
        assertThat(event.amount()).isEqualByComparingTo("200");
        assertThat(event.occurredAt()).isNotBlank();
    }

    @Test
    void transferWithInsufficientFunds() {
        Account from = account("Account-1", "100");
        Account to = account("Account-2", "0");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(from));
        when(accountRepository.findById(2L)).thenReturn(Optional.of(to));

        assertThatThrownBy(() -> transferService.transfer(1L, 2L, new BigDecimal("200")))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(from.getBalance()).isEqualByComparingTo("100");
        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(transactionRepository);
        verifyNoInteractions(eventProducer);
    }

    @Test
    void transferFromNonExistentAccount() {
        when(accountRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.transfer(999L, 2L, BigDecimal.TEN))
                .isInstanceOf(AccountNotFoundException.class);

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void transferToNonExistentAccount() {
        Account from = account("Account-1", "100");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(from));
        when(accountRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.transfer(1L, 999L, BigDecimal.TEN))
                .isInstanceOf(AccountNotFoundException.class);

        verify(accountRepository, never()).save(any(Account.class));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void transferAboveLargeTransferThreshold() {
        Account from = account("Account-1", "200000");
        Account to = account("Account-2", "0");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(from));
        when(accountRepository.findById(2L)).thenReturn(Optional.of(to));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransferService.TransferResult result =
                transferService.transfer(1L, 2L, new BigDecimal("150000"));

        assertThat(result.largeTransfer()).isTrue();
        assertThat(result.amount()).isEqualByComparingTo("150000");
        assertThat(result.largeTransferThreshold()).isEqualByComparingTo("100000");
    }
}
