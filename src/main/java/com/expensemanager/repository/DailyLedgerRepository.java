package com.expensemanager.repository;

import com.expensemanager.entity.DailyLedger;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyLedgerRepository extends JpaRepository<DailyLedger, Long> {

    Optional<DailyLedger> findByUserIdAndLedgerDate(Long userId, LocalDate ledgerDate);

    Optional<DailyLedger> findTopByUserIdOrderByLedgerDateDesc(Long userId);

    Optional<DailyLedger> findTopByUserIdAndLedgerDateLessThanOrderByLedgerDateDesc(Long userId, LocalDate date);

    List<DailyLedger> findByUserIdAndLedgerDateBetweenOrderByLedgerDateDesc(Long userId, LocalDate from, LocalDate to);
}
