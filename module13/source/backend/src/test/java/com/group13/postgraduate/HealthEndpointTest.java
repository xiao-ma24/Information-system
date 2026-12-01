package com.group13.postgraduate;

import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HealthEndpointTest {

    @Autowired
    private TestRestTemplate client;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void applicationStartsAndServesHealthWithoutDatabaseConfiguration() throws Exception {
        var response = client.getForEntity("/api/health", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(
                org.springframework.http.MediaType.APPLICATION_JSON)).isTrue();
        var result = mapper.readTree(response.getBody());
        assertThat(result.path("code").asText()).isEqualTo("OK");
        assertThat(result.path("data").path("status").asText()).isEqualTo("UP");
    }
}
