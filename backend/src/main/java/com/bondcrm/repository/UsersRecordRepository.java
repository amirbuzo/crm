package com.bondcrm.repository;
import com.bondcrm.model.UsersRecord;
import org.springframework.data.jpa.repository.*;
public interface UsersRecordRepository extends JpaRepository<UsersRecord,Integer>, JpaSpecificationExecutor<UsersRecord> {}
