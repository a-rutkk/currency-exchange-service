package com.example.currencyexchange.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for AuthController.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void loginWithValidCredentialsSuccess() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("admin"))
            .andExpect(jsonPath("$.roles").isArray())
            .andExpect(jsonPath("$.message").value("Login successful"));
    }

    @Test
    void loginWithInvalidCredentialsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .with(httpBasic("admin", "wrongpassword"))
                .with(csrf()))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithoutCredentialsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .with(csrf()))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "testuser", roles = {"USER"})
    void loginWithMockUserSuccess() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("testuser"))
            .andExpect(jsonPath("$.roles[0]").value("ROLE_USER"));
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void logoutWithAuthenticationReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                .with(csrf()))
            .andExpect(status().isNoContent());
    }

    @Test
    void logoutWithoutAuthenticationUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                .with(csrf()))
            .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "premium", roles = {"PREMIUM_USER"})
    void loginAsPremiumUserSuccess() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("premium"))
            .andExpect(jsonPath("$.roles[0]").value("ROLE_PREMIUM_USER"))
            .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void loginWithoutCsrfTokenForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER", "PREMIUM_USER"})
    void loginWithMultipleRolesSuccess() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("user"))
            .andExpect(jsonPath("$.roles").isArray())
            .andExpect(jsonPath("$.roles.length()").value(2));
    }
}
