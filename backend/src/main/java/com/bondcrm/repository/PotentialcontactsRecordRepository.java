package com.bondcrm.repository;
import com.bondcrm.model.PotentialcontactsRecord;
import org.springframework.data.jpa.repository.*;
public interface PotentialcontactsRecordRepository extends JpaRepository<PotentialcontactsRecord,Integer>, JpaSpecificationExecutor<PotentialcontactsRecord> {}
