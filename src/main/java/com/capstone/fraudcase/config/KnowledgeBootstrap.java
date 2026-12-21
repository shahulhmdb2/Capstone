package com.capstone.fraudcase.config;

import com.capstone.fraudcase.knowledge.PolicyKnowledgeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Ingests the synthetic policy pack on startup so retrieval works out of the box. */
@Component
public class KnowledgeBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBootstrap.class);
    private final PolicyKnowledgeService knowledge;

    public KnowledgeBootstrap(PolicyKnowledgeService knowledge) {
        this.knowledge = knowledge;
    }

    @Override
    public void run(ApplicationArguments args) {
        var result = knowledge.ingestAll();
        log.info("Policy knowledge ingested at startup: {}", result);
    }
}
