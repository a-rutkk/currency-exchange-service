package com.example.currencyexchange.security;

import com.example.currencyexchange.model.User;
import com.example.currencyexchange.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

/**
 * Custom UserDetailsService for loading users from database.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsernameWithRoles(username)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        
        log.info("Loading user: {}, enabled: {}, roles count: {}", username, user.getEnabled(), user.getRoles().size());
        
        var authorities = user.getRoles().stream()
            .map(role -> {
                log.info("Loading role: {} for user: {}", role.getName(), username);
                return new SimpleGrantedAuthority(role.getName());
            })
            .collect(Collectors.toList());
        
        log.info("Total authorities for {}: {}", username, authorities.size());
        
        return org.springframework.security.core.userdetails.User.builder()
            .username(user.getUsername())
            .password(user.getPassword())
            .disabled(!user.getEnabled())
            .authorities(authorities)
            .build();
    }
}
