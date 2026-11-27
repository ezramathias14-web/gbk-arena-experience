package com.gbkarena;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Test controller MVC & REST API. */
@SpringBootTest
@ActiveProfiles("test")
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
    void venueApiReturnsGoogleMapsData() throws Exception {
        mvc.perform(get("/api/venue")).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Stadion Utama Gelora Bung Karno"))
                .andExpect(jsonPath("$.directionsUrl").value(org.hamcrest.Matchers.startsWith("https://www.google.com/maps/dir/")))
                .andExpect(jsonPath("$.accessPoints.length()").value(12));
        mvc.perform(get("/api/venue/search").param("q", "Stasiun MRT terdekat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places[0].category").value("TRANSIT"))
                .andExpect(jsonPath("$.embedUrl").value(org.hamcrest.Matchers.containsString("output=embed")));
        mvc.perform(get("/api/venue/search").param("q", "restoran dan kafe"))
                .andExpect(jsonPath("$.places[0].category").value("FOOD"))
                .andExpect(jsonPath("$.places.length()").value(3));
        mvc.perform(get("/api/venue/search").param("q", "Stasiun MRT dan halte TransJakarta terdekat ke Stadion Utama GBK"))
                .andExpect(jsonPath("$.places.length()").value(4));
        mvc.perform(get("/events/jakarta-thunder-vs-surabaya-sharks"))
                .andExpect(content().string(containsString("maps.google.com/maps?q=")));
    }

    @Test
    void quoteRejectsEmptySelection() throws Exception {
        mvc.perform(post("/api/pricing/quote").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":1,\"seatIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }
}
