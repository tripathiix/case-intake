package com.caseintake.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The API over the committed files in the repository, as the UI uses it. No network. */
@SpringBootTest
@AutoConfigureMockMvc
class ApiControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void servesTheCatalog() throws Exception {
        mvc.perform(get("/api/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.catalog_version").exists())
                .andExpect(jsonPath("$.fields").isArray());
    }

    @Test
    void listsDocumentsWithTitles() throws Exception {
        mvc.perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem("D01")))
                .andExpect(jsonPath("$[0].title", not(emptyString())));
    }

    @Test
    void servesOneDocumentWithItsText() throws Exception {
        mvc.perform(get("/api/documents/D01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("D01"))
                .andExpect(jsonPath("$.text").isString());
    }

    @Test
    void unknownDocumentIsA404WithAJsonError() throws Exception {
        mvc.perform(get("/api/documents/NOPE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void pathTraversalIsRejected() throws Exception {
        mvc.perform(get("/api/documents/..%2F..%2Fsecret"))
                .andExpect(status().is4xxClientError());
    }
}
