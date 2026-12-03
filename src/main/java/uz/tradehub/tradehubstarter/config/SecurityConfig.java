package uz.tradehub.tradehubstarter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationConverter jwtAuthenticationConverter
    ) throws Exception {

        http.csrf(AbstractHttpConfigurer::disable);
        http.sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        http.authorizeHttpRequests(auth -> auth

                // Public endpoints
                .requestMatchers(HttpMethod.POST,
                        "/api/auth/register",
                        "/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/api/products/**").permitAll()

                // Product management
                .requestMatchers(HttpMethod.POST,
                        "/api/products").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT,
                        "/api/products/{id}").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE,
                        "/api/products/{id}").hasRole("ADMIN")

                // Order management
                .requestMatchers(HttpMethod.POST,
                        "/api/orders").hasRole("CUSTOMER")
                .requestMatchers(HttpMethod.GET,
                        "/api/orders/**").hasAnyRole("ADMIN", "CUSTOMER")
                .requestMatchers(HttpMethod.PATCH,
                        "/api/orders/{id}/pay").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH,
                        "/api/orders/{id}/cancel").hasAnyRole("ADMIN", "CUSTOMER")

                .anyRequest().denyAll()
        );

        http.oauth2ResourceServer(oauth2 -> oauth2.jwt(
             jwt-> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)
        ));

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider(UserDetailsService userDetailsService,
                                                         PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration
    ) throws Exception {
        return configuration.getAuthenticationManager();
    }

}
