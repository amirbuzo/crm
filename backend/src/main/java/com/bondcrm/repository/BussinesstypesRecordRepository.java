package com.bondcrm.repository;
import com.bondcrm.model.BussinesstypesRecord;
import org.springframework.data.jpa.repository.*;
public interface BussinesstypesRecordRepository extends JpaRepository<BussinesstypesRecord,Integer>, JpaSpecificationExecutor<BussinesstypesRecord> {}
