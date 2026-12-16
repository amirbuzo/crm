package com.bondcrm.repository;
import com.bondcrm.model.RequestsRecord;
import org.springframework.data.jpa.repository.*;
public interface RequestsRecordRepository extends JpaRepository<RequestsRecord,Integer>, JpaSpecificationExecutor<RequestsRecord> {}
