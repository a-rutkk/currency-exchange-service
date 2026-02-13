package com.example.currencyexchange;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Temporary utility to generate BCrypt password hashes.
 */
class PasswordHashGeneratorTest {
    
    @Test
    void generatePasswordHashes() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        
        System.out.println("user: " + encoder.encode("user"));
        System.out.println("premium: " + encoder.encode("premium"));
        System.out.println("admin: " + encoder.encode("admin"));
    }
}
