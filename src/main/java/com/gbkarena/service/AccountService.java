package com.gbkarena.service;

import com.gbkarena.dto.RegisterForm;
import com.gbkarena.model.User;
import com.gbkarena.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Registrasi & login pengguna. Password disimpan sebagai hash BCrypt di tabel app_user.
 * Pengguna tamu (pernah checkout tanpa akun) dapat "mengklaim" emailnya dengan mendaftar,
 * sehingga tiket lama otomatis muncul di halaman Akun Saya.
 */
@Service
public class AccountService implements UserDetailsService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AccountService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(RegisterForm form) {
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new BookingException("Konfirmasi password tidak sama.");
        }
        String email = form.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user != null && user.isRegistered()) {
            throw new BookingException("Email " + email + " sudah terdaftar. Silakan masuk.");
        }
        if (user == null) {
            user = new User(form.getFullName().trim(), email, blankToNull(form.getPhone()));
        } else {
            user.setFullName(form.getFullName().trim());
            if (form.getPhone() != null && !form.getPhone().isBlank()) user.setPhone(form.getPhone().trim());
        }
        user.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) {
        return email == null ? Optional.empty() : userRepository.findByEmailIgnoreCase(email);
    }

    /** Dipakai Spring Security saat login (username = email). */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmailIgnoreCase(email == null ? "" : email.trim())
                .filter(User::isRegistered)
                .orElseThrow(() -> new UsernameNotFoundException("Akun tidak ditemukan"));
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .roles(user.getRole())
                .build();
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
