package com.bondcrm.repository;
import com.bondcrm.model.StatesRecord;
import org.springframework.data.jpa.repository.*;
public interface StatesRecordRepository extends JpaRepository<StatesRecord,Integer>, JpaSpecificationExecutor<StatesRecord> {}
