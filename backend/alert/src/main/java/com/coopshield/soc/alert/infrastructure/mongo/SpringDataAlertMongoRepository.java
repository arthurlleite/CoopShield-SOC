package com.coopshield.soc.alert.infrastructure.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

interface SpringDataAlertMongoRepository extends MongoRepository<AlertDocument, String> {

    Optional<AlertDocument> findByMatchId(String matchId);
}
