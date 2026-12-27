package com.expensemanager.repository;

import com.expensemanager.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdAndUserId(Long id, Long userId);

    Optional<Payment> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    List<Payment> findByUserIdAndLedgerDateOrderByOccurredAtDesc(Long userId, LocalDate ledgerDate);

    @Query("SELECT COALESCE(SUM(p.amountPaise), 0) FROM Payment p WHERE p.userId = :userId AND p.ledgerDate = :ledgerDate")
    long sumAmountPaiseByUserIdAndLedgerDate(@Param("userId") Long userId, @Param("ledgerDate") LocalDate ledgerDate);
}
