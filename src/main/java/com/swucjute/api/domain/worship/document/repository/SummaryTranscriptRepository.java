package com.swucjute.api.domain.worship.document.repository;

import com.swucjute.api.domain.worship.summary.SummaryTranscript;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SummaryTranscriptRepository extends MongoRepository<SummaryTranscript, String> {}
