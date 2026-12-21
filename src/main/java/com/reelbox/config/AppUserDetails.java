package com.reelbox.config;

import com.reelbox.domain.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/** The logged-in principal: keeps only the user id; pages load the fresh User from the database. */
public record AppUserDetails(Long id, String email, String passwordHash, String role, boolean active)
        implements UserDetails {

    public static AppUserDetails of(User u) {
        return new AppUserDetails(u.getId(), u.getEmail(), u.getPasswordHash(), u.getRole().name(), u.isActive());
    }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
    @Override public boolean isEnabled() { return active; }
}
