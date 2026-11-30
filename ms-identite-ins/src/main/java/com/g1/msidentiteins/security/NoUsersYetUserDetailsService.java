package com.g1.msidentiteins.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * Placeholder that knows no users: every form login fails with "Bad credentials".
 * <p>
 * TODO(account-domain): delete this class and provide a database-backed
 * {@link UserDetailsService} (see {@link DefaultSecurityConfig#userDetailsService()}).
 */
class NoUsersYetUserDetailsService implements UserDetailsService {

    @Override
    public UserDetails loadUserByUsername(String username) {
        throw new UsernameNotFoundException("User accounts are not implemented yet");
    }
}
