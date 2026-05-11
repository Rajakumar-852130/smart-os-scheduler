package com.smartos.scheduler.repo;

import com.smartos.scheduler.entity.ProcessRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessRecordRepository extends JpaRepository<ProcessRecord, Long> {
}
