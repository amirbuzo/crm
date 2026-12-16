package com.bondcrm.repository;
import com.bondcrm.model.EmailRecord;
import org.springframework.data.jpa.repository.*;
public interface EmailRecordRepository extends JpaRepository<EmailRecord,Integer>, JpaSpecificationExecutor<EmailRecord> {}
