package com.embertrain.repository;

import com.embertrain.entity.RunActionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RunActionLogRepository extends JpaRepository<RunActionLog, Long> {
    List<RunActionLog> findByRunIdOrderBySeqAsc(String runId);
}
