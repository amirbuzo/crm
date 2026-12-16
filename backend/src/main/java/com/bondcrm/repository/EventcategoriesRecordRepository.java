package com.bondcrm.repository;
import com.bondcrm.model.EventcategoriesRecord;
import org.springframework.data.jpa.repository.*;
public interface EventcategoriesRecordRepository extends JpaRepository<EventcategoriesRecord,Integer>, JpaSpecificationExecutor<EventcategoriesRecord> {}
