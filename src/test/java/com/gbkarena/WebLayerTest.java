package com.gbkarena;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Test controller MVC & REST API. */
@SpringBootTest
@AutoConfigureMockMvc
class WebLayerTest {

    @Autowired MockMvc mvc;

    @Test
    void pagesRender() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(containsString("Explore Stadium")));
        mvc.perform(get("/events")).andExpect(status().isOk());
        mvc.perform(get("/events?type=concert")).andExpect(status().isOk());
        mvc.perform(get("/stadium")).andExpect(status().isOk());
        mvc.perform(get("/events/jakarta-thunder-vs-surabaya-sharks")).andExpect(status().isOk());
        mvc.perform(get("/events/jakarta-thunder-vs-surabaya-sharks/book?section=VIP")).andExpect(status().isOk());
        mvc.perform(get("/my-tickets")).andExpect(status().isOk());
        mvc.perform(get("/about")).andExpect(status().isOk());
    }

    @Test
    void unknownEventGives404() throws Exception {
        mvc.perform(get("/events/tidak-ada")).andExpect(status().isNotFound());
    }

    @Test
    void apiReturnsSectionsAndSeats() throws Exception {
        mvc.perform(get("/api/sections")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(6));
        mvc.perform(get("/api/events/1/sections/VVIP/seats")).andExpect(status().isOk())
                .andExpect(jsonPath("$.section.code").value("VVIP"))
                .andExpect(jsonPath("$.blocks.length()").value(2));
    }

    @Test
    void quoteRejectsEmptySelection() throws Exception {
        mvc.perform(post("/api/pricing/quote").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":1,\"seatIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }
}
