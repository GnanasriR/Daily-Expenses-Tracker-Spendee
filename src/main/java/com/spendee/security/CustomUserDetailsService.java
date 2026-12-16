package com.spendee.security;

import com.spendee.model.User;
import com.spendee.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String usernameOrEmail) throws UsernameNotFoundException {
        if (usernameOrEmail == null || usernameOrEmail.isBlank()) {
            throw new UsernameNotFoundException("Username or email is required");
        }
        String trimmed = usernameOrEmail.trim();
        User user = userRepository.findByUsernameOrEmail(trimmed, trimmed)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + trimmed));
        return new CustomUserDetails(user);
    }
}
