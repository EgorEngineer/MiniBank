package com.minibank.service;

import com.minibank.Account;
import com.minibank.Transaction;
import com.minibank.config.MinibankProperties;
import com.minibank.exception.AccountNotFoundException;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final MinibankProperties properties;

    public TransferService(AccountRepository accountRepository,
                           TransactionRepository transactionRepository,
                           MinibankProperties properties) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.properties = properties;
    }

    @Transactional
    public TransferResult transfer(Long fromAccountId, Long toAccountId, BigDecimal amount) {
        if (fromAccountId == null || toAccountId == null) {
            throw new IllegalArgumentException("Account ids are required");
        }
        if (fromAccountId.equals(toAccountId)) {
            throw new IllegalArgumentException("Source and destination accounts must differ");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }

        BigDecimal threshold = properties.largeTransferThreshold();
        boolean largeTransfer = amount.compareTo(threshold) >= 0;
        if (largeTransfer) {
            log.warn("Large transfer: {} from account {} to account {} (threshold: {})",
                    amount, fromAccountId, toAccountId, threshold);
        }

        Account from = accountRepository.findById(fromAccountId)
                .orElseThrow(() -> new AccountNotFoundException(fromAccountId));

        Account to = accountRepository.findById(toAccountId)
                .orElseThrow(() -> new AccountNotFoundException(toAccountId));

        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(fromAccountId);
        }

        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));

        LocalDateTime now = LocalDateTime.now();
        accountRepository.save(from);
        accountRepository.save(to);

        transactionRepository.save(new Transaction(from, amount.negate(), "TRANSFER_OUT", now));
        transactionRepository.save(new Transaction(to, amount, "TRANSFER_IN", now));

        return new TransferResult(amount, largeTransfer, threshold);
    }

    public record TransferResult(BigDecimal amount, boolean largeTransfer, BigDecimal largeTransferThreshold) {
    }
}
