package com.coopshield.soc.incident.infrastructure.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

interface SpringDataIncidentMongoRepository extends MongoRepository<IncidentDocument, String> {
}
