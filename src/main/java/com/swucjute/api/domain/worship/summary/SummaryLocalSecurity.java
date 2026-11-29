package com.swucjute.api.domain.worship.summary;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@Profile("summary-local & !prod & !dev")
public class SummaryLocalSecurity {
  @Bean
  public UserDetailsService summaryLocalUsers(
      @Value("${SUMMARY_LOCAL_USERNAME}") String username,
      @Value("${SUMMARY_LOCAL_PASSWORD}") String password,
      PasswordEncoder encoder) {
    if (username.isBlank() || password.length() < 16)
      throw new IllegalArgumentException(
          "Set SUMMARY_LOCAL_USERNAME and a password of at least 16 characters");
    return new InMemoryUserDetailsManager(
        User.withUsername(username).password(encoder.encode(password)).roles("ADMIN").build());
  }

  @Bean
  @Order(1)
  public SecurityFilterChain summaryLocalChain(HttpSecurity http) throws Exception {
    return http.securityMatcher("/api/v1/worships/**", "/api/v1/admin/worships/**")
        .csrf(c -> c.disable())
        .sessionManagement(
            s ->
                s.sessionCreationPolicy(
                    org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(HttpMethod.GET, "/api/v1/worships/**")
                    .permitAll()
                    .anyRequest()
                    .hasRole("ADMIN"))
        .httpBasic(org.springframework.security.config.Customizer.withDefaults())
        .build();
  }
}
