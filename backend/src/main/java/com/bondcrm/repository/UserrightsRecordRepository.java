package com.bondcrm.repository;
import com.bondcrm.model.UserrightsRecord;
import org.springframework.data.jpa.repository.*;
public interface UserrightsRecordRepository extends JpaRepository<UserrightsRecord,Integer>, JpaSpecificationExecutor<UserrightsRecord> {}
