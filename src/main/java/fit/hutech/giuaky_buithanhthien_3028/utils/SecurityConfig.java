package fit.hutech.giuaky_buithanhthien_3028.utils;

import fit.hutech.giuaky_buithanhthien_3028.services.OAuthService;
import fit.hutech.giuaky_buithanhthien_3028.services.UserService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true, jsr250Enabled = true)
@RequiredArgsConstructor
public class SecurityConfig {
    private final UserService userService;
    private final OAuthService oAuthService;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final LandingApiAccessEvaluator landingApiAccessEvaluator;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider auth = new DaoAuthenticationProvider(userService);
        auth.setPasswordEncoder(passwordEncoder);
        return auth;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(@NotNull HttpSecurity http) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sessionManagement -> sessionManagement
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/css/**", "/js/**", "/uploads/**", "/", "/register", "/error", "/books/search", "/auth/**", "/login", "/oauth2/**", "/login/oauth2/**")
                .permitAll()
                .requestMatchers("/forgot-password", "/reset-password")
                .permitAll()
                .requestMatchers("/api/landing/**")
                .access((authentication, context) ->
                        new AuthorizationDecision(landingApiAccessEvaluator.isAllowed(context.getRequest())))
                .requestMatchers("/api/momo/**")
                .permitAll()
                .requestMatchers("/admin/books", "/admin/books/**")
                .hasAnyAuthority("ADMIN")
                .requestMatchers("/admin/categories", "/admin/categories/**")
                .hasAnyAuthority("ADMIN")
                .requestMatchers("/admin/orders", "/admin/orders/**")
                .hasAnyAuthority("ADMIN")
                .requestMatchers("/admin/vouchers", "/admin/vouchers/**")
                .hasAnyAuthority("ADMIN")
                .requestMatchers("/admin/dashboard", "/admin/dashboard/**")
                .hasAnyAuthority("ADMIN")
                .requestMatchers("/admin")
                .hasAnyAuthority("ADMIN")
                .requestMatchers("/books", "/books/**", "/cart", "/cart/**", "/orders", "/orders/**")
                .hasAnyAuthority("ADMIN", "USER")
                .requestMatchers("/api/**")
                .hasAnyAuthority("ADMIN", "USER")
                .anyRequest().authenticated()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .deleteCookies("access_token")
                .permitAll()
            )
            .oauth2Login(oauth2 -> oauth2
                .loginPage("/login")
                .userInfoEndpoint(userInfo -> userInfo.userService(oAuthService))
                .defaultSuccessUrl("/", true)
                .failureUrl("/login?error")
            )
            .exceptionHandling(exceptionHandling -> exceptionHandling
                .accessDeniedPage("/403")
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }
}
