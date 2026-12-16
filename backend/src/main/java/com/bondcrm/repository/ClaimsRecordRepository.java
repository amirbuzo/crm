package com.bondcrm.repository;
import com.bondcrm.model.ClaimsRecord;
import org.springframework.data.jpa.repository.*;
public interface ClaimsRecordRepository extends JpaRepository<ClaimsRecord,Integer>, JpaSpecificationExecutor<ClaimsRecord> {}
