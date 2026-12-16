package com.bondcrm.repository;
import com.bondcrm.model.EventlogRecord;
import org.springframework.data.jpa.repository.*;
public interface EventlogRecordRepository extends JpaRepository<EventlogRecord,Integer>, JpaSpecificationExecutor<EventlogRecord> {}
