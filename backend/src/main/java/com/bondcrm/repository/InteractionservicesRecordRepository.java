package com.bondcrm.repository;
import com.bondcrm.model.InteractionservicesRecord;
import org.springframework.data.jpa.repository.*;
public interface InteractionservicesRecordRepository extends JpaRepository<InteractionservicesRecord,Integer>, JpaSpecificationExecutor<InteractionservicesRecord> {}
