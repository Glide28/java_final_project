package com.example.hellospring.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/register", "/openapi.yaml", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/contents/**", "/analytics/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/contents/{id}/view").permitAll()
                        .requestMatchers("/contents", "/contents/**", "/messages", "/messages/**").hasRole("EDITOR")
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(PortalUserRepository users) {
        return email -> users.findByEmailIgnoreCase(email)
                .map(value -> User.withUsername(value.getEmail())
                        .password(value.getPasswordHash())
                        .roles("EDITOR")
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
}
