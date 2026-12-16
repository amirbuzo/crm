package com.bondcrm.repository;
import com.bondcrm.model.RolesRecord;
import org.springframework.data.jpa.repository.*;
public interface RolesRecordRepository extends JpaRepository<RolesRecord,Integer>, JpaSpecificationExecutor<RolesRecord> {}
