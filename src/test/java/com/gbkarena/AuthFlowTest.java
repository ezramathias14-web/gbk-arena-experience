package com.gbkarena;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Login, registrasi (BCrypt) dan proteksi halaman akun. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AuthFlowTest {

    @Autowired MockMvc mvc;

    @Test
    void accountPageRequiresLogin() throws Exception {
        mvc.perform(get("/account")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void demoAccountCanLogIn() throws Exception {
        mvc.perform(formLogin("/login").userParameter("email").user("demo@gbkarena.test").password("demo12345"))
                .andExpect(authenticated().withUsername("demo@gbkarena.test"));
        mvc.perform(formLogin("/login").userParameter("email").user("demo@gbkarena.test").password("salah123"))
                .andExpect(unauthenticated());
    }

    @Test
    void registerLogsInAndShowsAccount() throws Exception {
        var session = mvc.perform(post("/register").with(csrf())
                        .param("fullName", "Sari Penguji").param("email", "sari@test.local")
                        .param("password", "rahasia123").param("confirmPassword", "rahasia123"))
                .andExpect(redirectedUrl("/account?welcome"))
                .andReturn().getRequest().getSession();
        mvc.perform(get("/account").session((org.springframework.mock.web.MockHttpSession) session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Halo, Sari Penguji")));
        // email yang sama tidak bisa didaftarkan dua kali
        mvc.perform(post("/register").with(csrf())
                        .param("fullName", "Sari Lagi").param("email", "SARI@test.local")
                        .param("password", "rahasia123").param("confirmPassword", "rahasia123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("sudah terdaftar")));
    }

    @Test
    void registerValidatesPasswords() throws Exception {
        mvc.perform(post("/register").with(csrf())
                        .param("fullName", "A").param("email", "a@test.local")
                        .param("password", "pendek").param("confirmPassword", "pendek"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Password minimal 8 karakter")));
    }

    @Test
    void formsRequireCsrfButApiDoesNot() throws Exception {
        mvc.perform(post("/checkout").param("eventId", "1").param("seatIds", "1")).andExpect(status().isForbidden());
        mvc.perform(get("/api/stadium/zone").param("x", "0").param("y", "20").param("z", "-110"))
                .andExpect(jsonPath("$.code").value("NORTH"));
    }
}
