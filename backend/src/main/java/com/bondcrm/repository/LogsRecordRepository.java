package com.bondcrm.repository;
import com.bondcrm.model.LogsRecord;
import org.springframework.data.jpa.repository.*;
public interface LogsRecordRepository extends JpaRepository<LogsRecord,Integer>, JpaSpecificationExecutor<LogsRecord> {}
