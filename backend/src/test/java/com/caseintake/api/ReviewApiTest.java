package com.caseintake.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;

import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Review actions over PATCH, written to a scratch folder so the tests never touch real reviews. */
@SpringBootTest(properties = "caseintake.reviews=target/test-reviews")
@AutoConfigureMockMvc
class ReviewApiTest {

    private static final String FIELD = "/api/documents/D01/cases/0/fields/";

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void clean() {
        FileSystemUtils.deleteRecursively(Path.of("target/test-reviews").toFile());
    }

    private String anyFieldOfType(String type) throws Exception {
        String catalog = mvc.perform(get("/api/catalog")).andReturn().getResponse().getContentAsString();
        var node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(catalog);
        for (var f : node.get("fields")) {
            if (f.get("type").asText().equals(type)) {
                return f.get("id").asText();
            }
        }
        throw new IllegalStateException("No field of type " + type);
    }

    @Test
    void acceptIsStoredAndCountedAsReviewed() throws Exception {
        String field = anyFieldOfType("coded");
        mvc.perform(patch(FIELD + field).contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"accepted\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['0']['" + field + "'].decision").value("accepted"));

        mvc.perform(get("/api/documents/D01"))
                .andExpect(jsonPath("$.reviews['0']['" + field + "'].decision").value("accepted"));
        mvc.perform(get("/api/documents"))
                .andExpect(jsonPath("$[?(@.id == 'D01')].reviewedCount").value(1));
    }

    @Test
    void anEditIsValidatedAgainstTheCatalog() throws Exception {
        String field = anyFieldOfType("coded");
        mvc.perform(patch(FIELD + field).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"edited\",\"value\":\"not-an-option\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("not one of the catalog options")));
    }

    @Test
    void aValidEditStoresTheNormalisedValueAndPendingClearsIt() throws Exception {
        String field = anyFieldOfType("integer");
        mvc.perform(patch(FIELD + field).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"edited\",\"value\":\"55\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['0']['" + field + "'].value").value(55));

        mvc.perform(patch(FIELD + field).contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"pending\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['0']").doesNotExist());
    }

    @Test
    void aMalformedRequestGetsAJsonError() throws Exception {
        String field = anyFieldOfType("coded");
        mvc.perform(patch(FIELD + field).contentType(MediaType.APPLICATION_JSON).content("hello"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("must be JSON")));
        mvc.perform(patch("/api/documents/D01/cases/one/fields/" + field).contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"accepted\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("caseIndex")));
    }

    @Test
    void unknownFieldCaseOrDecisionIsRejected() throws Exception {
        mvc.perform(patch(FIELD + "no_such_field").contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"accepted\"}"))
                .andExpect(status().isNotFound());
        String field = anyFieldOfType("coded");
        mvc.perform(patch("/api/documents/D01/cases/7/fields/" + field).contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"accepted\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(patch(FIELD + field).contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"maybe\"}"))
                .andExpect(status().isBadRequest());
    }
}
