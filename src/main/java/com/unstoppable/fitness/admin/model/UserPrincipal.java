package com.unstoppable.fitness.admin.model;

import com.unstoppable.fitness.admin.model.enums.Role;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

/**
 * UserDetails wrapper for AppUserDetailsService
 * UserDetails object is required for authentication but DB has User
 * AppUserDetailsService fetches user from DB - Wraps it with UserPrincipal to make it of type
 * UserDetails and returns it.
* */

@RequiredArgsConstructor
public class UserPrincipal implements UserDetails {

    private final User user;

    /**
     * One user can have only 1 authority
    */

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String grantedAuthorities = String.format("ROLE_%s", user.getRole());
        return Collections.singleton(new SimpleGrantedAuthority(grantedAuthorities));
    }

    @Override
    public @Nullable String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getEmail();
    }

    @Override
    public boolean isAccountNonExpired() {
        if (isAnyAdmin()) {
            return true;
        }
        return Boolean.TRUE.equals(user.getIsAccountNonExpired());
    }

    @Override
    public boolean isEnabled() {
        if (isAnyAdmin()) {
            return true;
        }
        return Boolean.TRUE.equals(user.getIsEnabled());
    }



    public boolean mustChangePassword() {
        return Boolean.TRUE.equals(user.getMustChangePassword());
    }

    /**
     * Admin and Super admin user cannot be expired -> Handling null pointer exception
     * by bypassing isEnabled & isAccountNotExpired check for Admin and Super Admin User
    */
    private boolean isAnyAdmin(){
        return user.getRole() == Role.SUPER_ADMIN ||  user.getRole() == Role.ADMIN;
    }

}
