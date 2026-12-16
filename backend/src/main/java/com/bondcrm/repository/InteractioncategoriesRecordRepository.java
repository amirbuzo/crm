package com.bondcrm.repository;
import com.bondcrm.model.InteractioncategoriesRecord;
import org.springframework.data.jpa.repository.*;
public interface InteractioncategoriesRecordRepository extends JpaRepository<InteractioncategoriesRecord,Integer>, JpaSpecificationExecutor<InteractioncategoriesRecord> {}
