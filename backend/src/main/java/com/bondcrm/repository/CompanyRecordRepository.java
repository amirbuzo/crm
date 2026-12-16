package com.bondcrm.repository;
import com.bondcrm.model.CompanyRecord;
import org.springframework.data.jpa.repository.*;
public interface CompanyRecordRepository extends JpaRepository<CompanyRecord,Integer>, JpaSpecificationExecutor<CompanyRecord> {}
