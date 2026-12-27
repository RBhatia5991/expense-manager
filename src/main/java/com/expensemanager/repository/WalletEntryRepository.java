package com.expensemanager.repository;

import com.expensemanager.entity.WalletEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WalletEntryRepository extends JpaRepository<WalletEntry, Long> {

    Optional<WalletEntry> findByUserIdAndLedgerDate(Long userId, LocalDate ledgerDate);

    List<WalletEntry> findByUserIdOrderByLedgerDateDesc(Long userId);

    @Query("SELECT COALESCE(SUM(w.amountPaise), 0) FROM WalletEntry w WHERE w.userId = :userId")
    long sumTotalWalletPaiseByUserId(@Param("userId") Long userId);
}
