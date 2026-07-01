package com.intern.agent.repository;

import com.intern.agent.entity.WorkRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface WorkRecordRepository extends JpaRepository<WorkRecord, Long> {
    List<WorkRecord> findByDateBetweenOrderByDateDesc(LocalDate start, LocalDate end);
    List<WorkRecord> findAllByOrderByDateDesc();
}
