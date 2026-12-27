package com.expensemanager.repository;

import com.expensemanager.entity.AppErrorLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppErrorLogRepository extends JpaRepository<AppErrorLog, Long> {

    long countByResolvedFalse();

    List<AppErrorLog> findTop100ByOrderByCreatedAtDesc();

    List<AppErrorLog> findTop100ByResolvedFalseOrderByCreatedAtDesc();
}
