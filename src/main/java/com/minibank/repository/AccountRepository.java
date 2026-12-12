package com.minibank.repository;

import com.minibank.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findByClientIdOrderByIdAsc(Long clientId);

    long countByClientId(Long clientId);
}
