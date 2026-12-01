package com.campus.clinic.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "clinic.prescription-backfill", havingValue = "true", matchIfMissing = true)
public class CodeBackfillRunner implements ApplicationRunner {

    private final CodingService codes;

    public CodeBackfillRunner(CodingService codes) {
        this.codes = codes;
    }

    @Override
    public void run(ApplicationArguments args) {
        int count = codes.backfillPrescriptions();
        if (count > 0) {
            org.slf4j.LoggerFactory.getLogger(CodeBackfillRunner.class)
                .info("已为 {} 张历史处方补统一处方号", count);
        }
    }
}
