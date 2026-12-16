package com.bondcrm.repository;
import com.bondcrm.model.AimsRecord;
import org.springframework.data.jpa.repository.*;
public interface AimsRecordRepository extends JpaRepository<AimsRecord,Integer>, JpaSpecificationExecutor<AimsRecord> {}
