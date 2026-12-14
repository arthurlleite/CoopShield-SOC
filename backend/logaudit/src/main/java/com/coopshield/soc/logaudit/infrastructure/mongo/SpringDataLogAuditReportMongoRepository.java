package com.coopshield.soc.logaudit.infrastructure.mongo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface SpringDataLogAuditReportMongoRepository extends MongoRepository<LogAuditReportDocument, String> {

    List<LogAuditReportDocument> findAllByOrderByGeneratedAtDesc(Pageable pageable);
}
