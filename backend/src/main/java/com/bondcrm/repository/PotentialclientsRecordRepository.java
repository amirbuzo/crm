package com.bondcrm.repository;
import com.bondcrm.model.PotentialclientsRecord;
import org.springframework.data.jpa.repository.*;
public interface PotentialclientsRecordRepository extends JpaRepository<PotentialclientsRecord,Integer>, JpaSpecificationExecutor<PotentialclientsRecord> {}
