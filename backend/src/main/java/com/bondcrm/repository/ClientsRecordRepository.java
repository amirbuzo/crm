package com.bondcrm.repository;
import com.bondcrm.model.ClientsRecord;
import org.springframework.data.jpa.repository.*;
public interface ClientsRecordRepository extends JpaRepository<ClientsRecord,Integer>, JpaSpecificationExecutor<ClientsRecord> {}
