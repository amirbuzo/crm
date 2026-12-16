package com.bondcrm.repository;
import com.bondcrm.model.EventsRecord;
import org.springframework.data.jpa.repository.*;
public interface EventsRecordRepository extends JpaRepository<EventsRecord,Integer>, JpaSpecificationExecutor<EventsRecord> {}
