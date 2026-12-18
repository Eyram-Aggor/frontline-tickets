package com.frontline.tickets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks that the committed openapi.yaml still describes the running application. Both documents
 * are parsed and compared as data, so key order and formatting do not matter, and the servers
 * entry is ignored because the test server's URL differs from the one in the exported file. When
 * an endpoint is added or changed, re-exporting the file from /v3/api-docs.yaml keeps this green.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiSpecTest {

    private static final Path COMMITTED_SPEC = Path.of("openapi.yaml");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void committedSpecMatchesTheRunningApplication() throws Exception {
        String live = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String committed = Files.readString(COMMITTED_SPEC);

        assertEquals(withoutServers(committed), withoutServers(live),
                "openapi.yaml is out of date, so re-export it from /v3/api-docs.yaml");
    }

    private static Map<String, Object> withoutServers(String spec) {
        Map<String, Object> document = new Yaml().load(spec);
        document.remove("servers");
        return document;
    }
}
