package com.minibank;

import com.minibank.kafka.TransferEvent;
import com.minibank.kafka.TransferEventProducer;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransferIntegrationTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ClientRepository clientRepository;

  @Autowired
  private AccountRepository accountRepository;

  @Autowired
  private TransactionRepository transactionRepository;

  @MockitoBean
  private TransferEventProducer eventProducer;

  private Long fromAccountId;
  private Long toAccountId;

  @BeforeEach
  void setUp() {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    Client client = clientRepository.save(new Client("Integration", "it-" + UUID.randomUUID() + "@test.local"));

    Account from = new Account(client, "IT-FROM-" + suffix);
    from.setBalance(new BigDecimal("1000"));
    Account to = new Account(client, "IT-TO-" + suffix);
    to.setBalance(BigDecimal.ZERO);
    accountRepository.save(from);
    accountRepository.save(to);

    fromAccountId = from.getId();
    toAccountId = to.getId();
  }

  @Test
  void successfulTransferReturnsOkAndChangesBalances() throws Exception {
    mockMvc.perform(post("/api/transfers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(jsonBody(fromAccountId, toAccountId, "300")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("Transfer completed successfully"))
        .andExpect(jsonPath("$.largeTransfer").value(false));

    assertThat(balanceOf(fromAccountId)).isEqualByComparingTo("700");
    assertThat(balanceOf(toAccountId)).isEqualByComparingTo("300");
    verify(eventProducer).publish(any(TransferEvent.class));
  }

  @Test
  void transferWithInsufficientFunds() throws Exception {
    mockMvc.perform(post("/api/transfers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(jsonBody(fromAccountId, toAccountId, "5000")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("Not enough money on account " + fromAccountId));

    assertThat(balanceOf(fromAccountId)).isEqualByComparingTo("1000");
    assertThat(balanceOf(toAccountId)).isEqualByComparingTo("0");
  }

  @Test
  void transferFromNonExistentAccount() throws Exception {
    mockMvc.perform(post("/api/transfers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(jsonBody(999_999_999L, toAccountId, "100")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Account not found: 999999999"));

    assertThat(balanceOf(toAccountId)).isEqualByComparingTo("0");
  }

  @Test
  void transactionalRollsBackEverything() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    Client client = clientRepository.save(new Client("Rollback", "rb-" + UUID.randomUUID() + "@test.local"));

    BigDecimal maxBalance = new BigDecimal("999999999999999.9999");
    Account from = new Account(client, "RB-FROM-" + suffix);
    from.setBalance(maxBalance);
    Account to = new Account(client, "RB-TO-" + suffix);
    to.setBalance(maxBalance);
    accountRepository.save(from);
    accountRepository.save(to);
    Long fromId = from.getId();
    Long toId = to.getId();

    long transactionsBefore = transactionRepository.count();

    int status = captureErrorStatus(fromId, toId, maxBalance.toPlainString());
    assertThat(status).isNotEqualTo(200);
    assertThat(balanceOf(fromId)).isEqualByComparingTo(maxBalance);
    assertThat(balanceOf(toId)).isEqualByComparingTo(maxBalance);
    assertThat(transactionRepository.count()).isEqualTo(transactionsBefore);
    verifyNoInteractions(eventProducer);
  }

  private int captureErrorStatus(Long fromId, Long toId, String amount) throws Exception {
    try {
      return mockMvc.perform(post("/api/transfers")
              .contentType(MediaType.APPLICATION_JSON)
              .content(jsonBody(fromId, toId, amount)))
          .andReturn().getResponse().getStatus();
    } catch (Exception exception) {
      return 500;
    }
  }

  private BigDecimal balanceOf(Long accountId) {
    return accountRepository.findById(accountId).orElseThrow().getBalance();
  }

  private String jsonBody(Long fromAccountId, Long toAccountId, String amount) {
    return """
        {"fromAccountId": %d, "toAccountId": %d, "amount": %s}"""
        .formatted(fromAccountId, toAccountId, amount);
  }
}
