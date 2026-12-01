package com.ustb.research.state;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "m10.seed-demo", havingValue = "true")
public class StateSeeder implements ApplicationRunner {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final ResearchStateService stateService;

    public StateSeeder(JdbcTemplate jdbc, ObjectMapper mapper, ResearchStateService stateService) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.stateService = stateService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        for (ResearchSection section : ResearchSection.values()) {
            Boolean exists = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM " + section.table + ")", Boolean.class);
            if (Boolean.TRUE.equals(exists)) return;
        }
        try (InputStream input = new ClassPathResource("seed-state.json").getInputStream()) {
            Map<String, List<Map<String, Object>>> seed = mapper.readValue(
                    input, new TypeReference<>() {
                    });
            stateService.save(seed);
            System.out.println("科研管理演示数据已写入 research_mgmt");
        }
    }
}
