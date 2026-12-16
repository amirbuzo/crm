package com.bondcrm.repository;
import com.bondcrm.model.ReferencaRecord;
import org.springframework.data.jpa.repository.*;
public interface ReferencaRecordRepository extends JpaRepository<ReferencaRecord,Integer>, JpaSpecificationExecutor<ReferencaRecord> {}
