package com.bondcrm.repository;
import com.bondcrm.model.PrioritiesRecord;
import org.springframework.data.jpa.repository.*;
public interface PrioritiesRecordRepository extends JpaRepository<PrioritiesRecord,Integer>, JpaSpecificationExecutor<PrioritiesRecord> {}
