package com.caseintake.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the real embedded server, as start.sh does. A mock servlet context resolves relative paths
 * differently from Tomcat, so this catches configuration that only fails in a real server.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealServerTest {

    @Autowired
    private TestRestTemplate http;

    @Test
    void servesTheCatalogOverHttp() {
        ResponseEntity<String> response = http.getForEntity("/api/catalog", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("catalog_version");
    }
}
