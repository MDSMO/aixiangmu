package com.crypto.repository;

import com.crypto.entity.PortfolioLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface PortfolioLogRepository extends JpaRepository<PortfolioLog, Long> {

    List<PortfolioLog> findByCreatedAtAfter(LocalDateTime from);
}
