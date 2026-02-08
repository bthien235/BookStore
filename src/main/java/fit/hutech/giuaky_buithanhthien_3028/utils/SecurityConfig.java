package fit.hutech.giuaky_buithanhthien_3028.utils;

import fit.hutech.giuaky_buithanhthien_3028.services.OAuthService;
import fit.hutech.giuaky_buithanhthien_3028.services.UserService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true, jsr250Enabled = true)
@RequiredArgsConstructor
public class SecurityConfig {
    private final OAuthService oAuthService;
    private final UserService userService;

    @Bean
    public UserDetailsService userDetailsService() {
        return new UserService();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider auth = new DaoAuthenticationProvider(userDetailsService);
        auth.setPasswordEncoder(passwordEncoder);
        return auth;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(@NotNull HttpSecurity http) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/css/**", "/js/**", "/", "/oauth/**", "/register", "/error", "/books/search")
                .permitAll()
                .requestMatchers("/api/momo/**")
                .permitAll()
                .requestMatchers("/books/edit/**", "/books/add", "/books/delete")
                .hasAnyAuthority("ADMIN")
                .requestMatchers("/books", "/books/**", "/cart", "/cart/**", "/orders", "/orders/**")
                .hasAnyAuthority("ADMIN", "USER")
                .requestMatchers("/api/**")
                .hasAnyAuthority("ADMIN", "USER")
                .anyRequest().authenticated()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login")
                .deleteCookies("JSESSIONID")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .permitAll()
            )
            .formLogin(formLogin -> formLogin
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .defaultSuccessUrl("/")
                .failureUrl("/login?error")
                .permitAll()
            )
            .oauth2Login(oauth2Login -> oauth2Login
                .loginPage("/login")
                .failureUrl("/login?error")
                .userInfoEndpoint(userInfoEndpoint -> userInfoEndpoint
                    .userService(oAuthService) // Sử dụng OAuthService đã sửa import
                )
                .successHandler((request, response, authentication) -> {
                    var oauthUser = (OAuth2User) authentication.getPrincipal();
                    
                    String email = oauthUser.getAttribute("email");
                    String name = oauthUser.getAttribute("name");
                    
                    if(name == null) {
                         name = oauthUser.getAttribute("login");
                    }
                    
                    // Lưu user OAuth2 vào database
                    userService.saveOauthUser(email, name);
                    
                    // Load user từ database với đầy đủ authorities
                    UserDetails dbUser = userService.loadUserByUsername(email);
                    
                    // Tạo authentication mới với authorities từ database
                    Authentication newAuth = new UsernamePasswordAuthenticationToken(
                        dbUser, 
                        null, 
                        dbUser.getAuthorities()
                    );
                    SecurityContextHolder.getContext().setAuthentication(newAuth);
                    
                    response.sendRedirect("/");
                })
                .permitAll()
            )
            .rememberMe(rememberMe -> rememberMe
                .key("hutech")
                .rememberMeCookieName("hutech")
                .tokenValiditySeconds(24 * 60 * 60)
                .userDetailsService(userDetailsService())
            )
            .exceptionHandling(exceptionHandling -> exceptionHandling
                .accessDeniedPage("/403")
            )
            .sessionManagement(sessionManagement -> sessionManagement
                .maximumSessions(1)
                .expiredUrl("/login")
            )
            .build();
    }
}