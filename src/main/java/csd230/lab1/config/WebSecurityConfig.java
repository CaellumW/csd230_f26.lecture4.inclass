package csd230.lab1.config;

import csd230.lab1.auth.JwtAuthorizationFilter; // NEW
import csd230.lab1.services.CustomUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager; // NEW
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer; // NEW
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration; // NEW
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter; // NEW
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import java.util.Arrays;


@Configuration
@EnableWebSecurity
public class WebSecurityConfig {
    private final CustomUserDetailsService userDetailsService;
    private final JwtAuthorizationFilter jwtAuthorizationFilter; // NEW: Added

    public WebSecurityConfig(CustomUserDetailsService userDetailsService, JwtAuthorizationFilter jwtAuthorizationFilter) {
        this.userDetailsService = userDetailsService;
        this.jwtAuthorizationFilter = jwtAuthorizationFilter;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, Environment environment) throws Exception {
        boolean render = environment.acceptsProfiles(Profiles.of("render"));
        http
                .authorizeHttpRequests((requests) -> requests
                        .requestMatchers(request -> render && request.getRequestURI().startsWith("/h2-console")).denyAll() //keep
                        .requestMatchers(request -> render
                                && ("GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod()))
                                && (Arrays.asList(RenderSpaConfig.DOCUMENT_PATHS).contains(request.getRequestURI())
                                || request.getRequestURI().equals("/index.html")
                                || request.getRequestURI().equals("/favicon.svg")
                                || request.getRequestURI().equals("/icons.svg")
                                || request.getRequestURI().startsWith("/assets/"))).permitAll()
                        .requestMatchers(
                                "/h2-console/**",
                                "/login", "/register",
                                "/css/**", "/js/**",
                                "/error").permitAll()
                        .requestMatchers(
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs.yaml"
                        ).permitAll()
                        .requestMatchers(request -> !render
                                && request.getRequestURI().startsWith("/api/rest/"))
                        .permitAll()
                        .requestMatchers(request -> render
                                && "GET".equals(request.getMethod())
                                && (request.getRequestURI().equals("/api/rest/books")
                                || request.getRequestURI().equals("/api/rest/magazines")))
                        .permitAll()
                        .requestMatchers("/api/rest/auth/**").permitAll()
                        .requestMatchers("/books/add", "/books/edit/**", "/books/delete/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/rest/carts/mine").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/rest/carts/mine/products/*").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/rest/carts/mine/products/*").hasAnyRole("USER", "ADMIN")
                        .requestMatchers("/api/rest/carts", "/api/rest/carts/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/rest/**").hasAnyRole("USER", "ADMIN") // keep
                        .requestMatchers("/api/rest/**").hasRole("ADMIN") //keep
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            if (request.getRequestURI().startsWith("/api/rest/")) {
                                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            } else {
                                response.sendRedirect("/login");
                            }
                        })
                )
                .addFilterBefore(jwtAuthorizationFilter, UsernamePasswordAuthenticationFilter.class)
                .formLogin((form) -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/books", true)
                        .permitAll()
                )
                .logout((logout) -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .permitAll()
                );

        if (!render) {
            http.headers(headers ->
                    headers.frameOptions(frameOptions -> frameOptions.disable()));
        }

        http.csrf(csrf -> csrf
                .ignoringRequestMatchers("/h2-console/**", "/api/rest/**")
        );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }
}
