package com.minibank.repository;

import com.minibank.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    @Query("SELECT a FROM Account a WHERE a.client.id = :clientId ORDER BY a.id")
    List<Account> findByClientId(@Param("clientId") Long clientId);

    @Query("SELECT COUNT(a) FROM Account a WHERE a.client.id = :clientId")
    long countByClientId(@Param("clientId") Long clientId);
}
