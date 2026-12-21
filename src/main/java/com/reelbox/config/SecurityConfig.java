package com.reelbox.config;

import com.reelbox.repo.UserRepository;
import com.reelbox.web.Flash;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder(); // bcrypt
    }

    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return email -> users.findByEmailIgnoreCase(email.trim())
                .map(AppUserDetails::of)
                .orElseThrow(() -> new UsernameNotFoundException("No such user"));
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, UserDetailsService uds, UserRepository users,
                                    @Value("${reelbox.secret-key}") String secretKey) throws Exception {
        var requestCache = new HttpSessionRequestCache();
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/css/**", "/posters/**", "/favicon.ico", "/error", "/healthz").permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/movies", "/movies/*", "/actors", "/actors/*",
                        "/directors/*", "/auth/login", "/auth/register").permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/register").permitAll()
                // admin-only actions inside the staff area
                .requestMatchers(HttpMethod.POST, "/admin/rentals/*/waive", "/admin/movies/*/delete",
                        "/admin/users/*").hasRole("ADMIN")
                .requestMatchers("/admin/**").hasAnyRole("STAFF", "ADMIN")
                .anyRequest().authenticated())
            .requestCache(rc -> rc.requestCache(requestCache))
            .formLogin(form -> form
                .loginPage("/auth/login")
                .usernameParameter("email")
                .successHandler((req, res, authn) -> {
                    var user = (AppUserDetails) authn.getPrincipal();
                    // ?next=/relative/path first, then the page that sent them to log in, then a default
                    String next = Flash.safeNext(req.getParameter("next"));
                    SavedRequest saved = requestCache.getRequest(req, res);
                    String url = next != null ? req.getContextPath() + next
                            : saved != null ? saved.getRedirectUrl()
                            : req.getContextPath() + (user.role().equals("CUSTOMER") ? "/" : "/admin");
                    requestCache.removeRequest(req, res);
                    String first = users.findById(user.id()).map(u -> u.getFirstName()).orElse("");
                    Flash.addFromFilter(req, res, "success", "Welcome back, " + first + "!");
                    res.sendRedirect(url);
                })
                .failureHandler((req, res, ex) -> res.sendRedirect(req.getContextPath()
                        + (ex instanceof DisabledException ? "/auth/login?disabled" : "/auth/login?error")))
                .permitAll())
            .rememberMe(rm -> rm.key(secretKey).rememberMeParameter("remember").userDetailsService(uds))
            .logout(out -> out
                .logoutUrl("/auth/logout")
                .logoutSuccessHandler((req, res, authn) -> {
                    Flash.addFromFilter(req, res, "info", "You have been logged out.");
                    res.sendRedirect(req.getContextPath() + "/");
                }));
        return http.build();
    }
}
