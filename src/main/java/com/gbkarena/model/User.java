package com.gbkarena.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "app_user") // "user" adalah kata kunci di beberapa database
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, unique = true, length = 160)
    private String email;

    @Column(length = 30)
    private String phone;

    /** Hash BCrypt. Null = pengguna tamu (checkout tanpa akun) yang belum mendaftar. */
    @Column(length = 100)
    private String passwordHash;

    @Column(length = 20)   // nullable agar kolom bisa ditambahkan ke database lama (ddl-auto=update)
    private String role = "USER";

    private LocalDateTime createdAt = LocalDateTime.now();

    protected User() { }

    public User(String fullName, String email, String phone) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getRole() { return role == null ? "USER" : role; }
    public boolean isRegistered() { return passwordHash != null; }
}
