package com.example.currencyexchange.controller;

import com.example.currencyexchange.dto.LoginResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * REST controller for authentication operations.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Authentication operations")
public class AuthController {

    @PostMapping("/login")
    @Operation(
        summary = "Login and verify credentials",
        description = "Returns information about the authenticated user. "
                + "Use Basic Authentication header with username and password.",
        security = @SecurityRequirement(name = "basicAuth")
    )
    public ResponseEntity<LoginResponse> login() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).build();
        }
        
        String username = authentication.getName();
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());
        
        LoginResponse response = new LoginResponse(
            username, 
            roles, 
            "Login successful"
        );
        
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    @Operation(
        summary = "Logout current user",
        description = "Invalidates the current session and logs out the user. "
                + "For Basic Auth, returns 401 to clear cached credentials.",
        security = @SecurityRequirement(name = "basicAuth")
    )
    public ResponseEntity<String> logout(HttpServletRequest request, HttpServletResponse response) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            new SecurityContextLogoutHandler().logout(request, response, auth);
        }
        
        // Force browser to clear cached Basic Auth credentials
        response.setHeader("WWW-Authenticate", "Basic realm=\"Logged Out\"");
        return ResponseEntity.status(401).body("Logged out successfully. Please login again.");
    }
}
