package com.bondcrm.repository;
import com.bondcrm.model.CitiesRecord;
import org.springframework.data.jpa.repository.*;
public interface CitiesRecordRepository extends JpaRepository<CitiesRecord,Integer>, JpaSpecificationExecutor<CitiesRecord> {}
