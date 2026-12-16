package com.bondcrm.repository;
import com.bondcrm.model.ContractsRecord;
import org.springframework.data.jpa.repository.*;
public interface ContractsRecordRepository extends JpaRepository<ContractsRecord,Integer>, JpaSpecificationExecutor<ContractsRecord> {}
