package com.ebr.simulation.auth.service;

import com.ebr.simulation.auth.entity.User;
import com.ebr.simulation.auth.repository.UserRepository;
import com.ebr.simulation.common.security.CurrentUser;
import java.util.Collection;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public AppUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        Collection<GrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.getName().name()))
                .collect(Collectors.toSet());
        return new AppUserPrincipal(user, authorities);
    }

    public static class AppUserPrincipal extends org.springframework.security.core.userdetails.User {

        private final CurrentUser currentUser;

        public AppUserPrincipal(User user, Collection<? extends GrantedAuthority> authorities) {
            super(user.getUsername(), user.getPasswordHash(), user.isEnabled(), true, true, true, authorities);
            this.currentUser = new CurrentUser(user.getId(), user.getUsername());
        }

        public CurrentUser getCurrentUser() {
            return currentUser;
        }
    }
}
