package com.bondcrm.repository;
import com.bondcrm.model.ContracttypesRecord;
import org.springframework.data.jpa.repository.*;
public interface ContracttypesRecordRepository extends JpaRepository<ContracttypesRecord,Integer>, JpaSpecificationExecutor<ContracttypesRecord> {}
