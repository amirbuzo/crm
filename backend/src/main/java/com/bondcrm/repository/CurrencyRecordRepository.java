package com.bondcrm.repository;
import com.bondcrm.model.CurrencyRecord;
import org.springframework.data.jpa.repository.*;
public interface CurrencyRecordRepository extends JpaRepository<CurrencyRecord,Integer>, JpaSpecificationExecutor<CurrencyRecord> {}
