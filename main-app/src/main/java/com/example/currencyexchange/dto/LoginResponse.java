package com.example.currencyexchange.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO for login response.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class LoginResponse {
    private String username;
    private List<String> roles;
    private String message;
}
