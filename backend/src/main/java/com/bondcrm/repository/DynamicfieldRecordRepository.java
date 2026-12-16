package com.bondcrm.repository;
import com.bondcrm.model.DynamicfieldRecord;
import org.springframework.data.jpa.repository.*;
public interface DynamicfieldRecordRepository extends JpaRepository<DynamicfieldRecord,Integer>, JpaSpecificationExecutor<DynamicfieldRecord> {}
