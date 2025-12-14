package com.crypto.repository;

import com.crypto.entity.ComprehensiveReport;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ComprehensiveReportRepository extends JpaRepository<ComprehensiveReport, Long> {

    /**
     * 获取最新报告
     */
    Optional<ComprehensiveReport> findTopByOrderByCreatedAtDesc();

    /**
     * 根据日期查找报告
     */
    Optional<ComprehensiveReport> findByReportDate(LocalDate reportDate);

    /**
     * 获取报告列表（按创建时间倒序）
     */
    List<ComprehensiveReport> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
