package com.bondcrm.repository;
import com.bondcrm.model.UserpermissionRecord;
import org.springframework.data.jpa.repository.*;
public interface UserpermissionRecordRepository extends JpaRepository<UserpermissionRecord,Integer>, JpaSpecificationExecutor<UserpermissionRecord> {}
