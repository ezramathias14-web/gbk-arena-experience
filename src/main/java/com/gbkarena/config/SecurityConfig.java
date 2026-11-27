package com.gbkarena.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;

/**
 * Keamanan: login form (email + password BCrypt). Semua halaman publik tetap bisa dibuka tanpa login
 * (termasuk checkout sebagai tamu); hanya /account yang wajib login.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/account/**").authenticated()
                        .anyRequest().permitAll())
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("email")
                        .defaultSuccessUrl("/account")
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/?logout"))
                // REST API (dipanggil fetch JSON) & H2 console tidak memakai token CSRF form
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**", "/h2-console/**"))
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                // Siapkan token CSRF (dan session-nya) di awal request. Tanpa ini, halaman besar yang sudah
                // mulai dikirim ke browser gagal saat Thymeleaf menyisipkan token ke form di bagian bawah.
                .addFilterAfter((req, res, chain) -> {
                    CsrfToken token = (CsrfToken) req.getAttribute(CsrfToken.class.getName());
                    if (token != null) token.getToken();
                    chain.doFilter(req, res);
                }, CsrfFilter.class);
        return http.build();
    }
}
