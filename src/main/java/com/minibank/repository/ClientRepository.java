package com.minibank.repository;

import com.minibank.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClientRepository extends JpaRepository<Client, Long> {

    Optional<Client> findByEmail(String email);

    List<Client> findByNameContainingIgnoreCaseOrderByIdAsc(String name);

    @Query("""
            SELECT DISTINCT c
            FROM Client c
            LEFT JOIN FETCH c.accounts
            ORDER BY c.id
            """)
    List<Client> findAllWithAccounts();

    @Query("""
            SELECT DISTINCT c
            FROM Client c
            LEFT JOIN FETCH c.accounts
            WHERE c.id = :clientId
            """)
    Optional<Client> findClientWithAccounts(@Param("clientId") Long clientId);
}
