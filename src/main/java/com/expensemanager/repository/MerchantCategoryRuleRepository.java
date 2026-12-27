package com.expensemanager.repository;

import com.expensemanager.entity.MerchantCategoryRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MerchantCategoryRuleRepository extends JpaRepository<MerchantCategoryRule, Long> {

    Optional<MerchantCategoryRule> findByUserIdAndNormalizedMerchant(Long userId, String normalizedMerchant);
}
