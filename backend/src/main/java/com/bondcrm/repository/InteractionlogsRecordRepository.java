package com.bondcrm.repository;
import com.bondcrm.model.InteractionlogsRecord;
import org.springframework.data.jpa.repository.*;
public interface InteractionlogsRecordRepository extends JpaRepository<InteractionlogsRecord,Integer>, JpaSpecificationExecutor<InteractionlogsRecord> {}
