package com.bondcrm.repository;
import com.bondcrm.model.AssignsRecord;
import org.springframework.data.jpa.repository.*;
public interface AssignsRecordRepository extends JpaRepository<AssignsRecord,Integer>, JpaSpecificationExecutor<AssignsRecord> {}
