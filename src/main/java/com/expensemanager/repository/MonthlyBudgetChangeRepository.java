package com.expensemanager.repository;

import com.expensemanager.entity.MonthlyBudgetChange;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MonthlyBudgetChangeRepository extends JpaRepository<MonthlyBudgetChange, Long> {

    Optional<MonthlyBudgetChange> findByUserIdAndYearMonthAndEffectiveFromDay(
            Long userId,
            String yearMonth,
            int effectiveFromDay
    );

    Optional<MonthlyBudgetChange> findFirstByUserIdAndYearMonthAndEffectiveFromDayLessThanEqualOrderByEffectiveFromDayDesc(
            Long userId,
            String yearMonth,
            int dayOfMonth
    );

    Optional<MonthlyBudgetChange> findFirstByUserIdAndYearMonthLessThanOrderByYearMonthDescEffectiveFromDayDesc(
            Long userId,
            String yearMonth
    );
}
