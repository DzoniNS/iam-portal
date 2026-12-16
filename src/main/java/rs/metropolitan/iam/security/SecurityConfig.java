package rs.metropolitan.iam.security;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, org.springframework.jdbc.core.JdbcTemplate jdbc) throws Exception {
        http
            .addFilterBefore(new SessionValidityFilter(jdbc), org.springframework.security.web.access.intercept.AuthorizationFilter.class)
            .sessionManagement(session -> session.sessionFixation(fixation -> fixation.changeSessionId()))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'"))
                .referrerPolicy(referrer -> referrer.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                .requestMatchers(HttpMethod.GET, "/login", "/access-denied", "/css/**", "/js/portal.js", "/favicon.svg").permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/dashboard").authenticated()
                .requestMatchers(HttpMethod.GET, "/resources").authenticated()
                .requestMatchers(HttpMethod.GET, "/requests/new", "/requests/{id:[0-9]+}").authenticated()
                .requestMatchers(HttpMethod.GET, "/requests/mine", "/requests/mine/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/requests").authenticated()
                .requestMatchers(HttpMethod.GET, "/manager/requests", "/manager/requests/**").hasRole("MANAGER")
                .requestMatchers(HttpMethod.POST, "/requests/*/approve", "/requests/*/reject").hasAnyRole("MANAGER", "IT_SECURITY")
                .requestMatchers(HttpMethod.POST, "/requests/*/revoke").authenticated()
                .requestMatchers(HttpMethod.POST, "/requests/*/complete").hasRole("IAM_ADMIN")
                .requestMatchers(HttpMethod.GET, "/admin/requests", "/admin/grants").hasRole("IAM_ADMIN")
                .requestMatchers("/admin/users", "/admin/users/**", "/admin/resources", "/admin/resources/**")
                    .hasRole("IAM_ADMIN")
                .requestMatchers(HttpMethod.GET, "/requests/all", "/requests/all/**",
                    "/audit", "/audit/**", "/statistics", "/statistics/**")
                    .hasAnyRole("IAM_ADMIN", "IT_SECURITY", "AUDITOR")
                .anyRequest().denyAll())
            .formLogin(form -> form.loginPage("/login")
                .defaultSuccessUrl("/dashboard", true)
                .failureUrl("/login?error").permitAll())
            .logout(logout -> logout.logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true).clearAuthentication(true)
                .deleteCookies("JSESSIONID"))
            .exceptionHandling(errors -> errors.accessDeniedPage("/access-denied"));
        // CSRF remains enabled. Logout requires POST with a valid CSRF token.
        return http.build();
    }
}
