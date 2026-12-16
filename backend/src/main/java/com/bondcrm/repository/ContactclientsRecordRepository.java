package com.bondcrm.repository;
import com.bondcrm.model.ContactclientsRecord;
import org.springframework.data.jpa.repository.*;
public interface ContactclientsRecordRepository extends JpaRepository<ContactclientsRecord,Integer>, JpaSpecificationExecutor<ContactclientsRecord> {}
