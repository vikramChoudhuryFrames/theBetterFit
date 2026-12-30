package com.thebetterfit.security;

import com.thebetterfit.account.RegistrationService;
import com.thebetterfit.account.User;
import com.thebetterfit.account.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads user credentials by normalized email for Spring Security authentication.
 */
@Service
public class AccountUserDetailsService implements UserDetailsService {

	private final UserRepository userRepository;

	public AccountUserDetailsService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		String normalizedEmail = RegistrationService.normalizeEmail(username);
		User user = userRepository.findByEmail(normalizedEmail)
				.orElseThrow(() -> new UsernameNotFoundException("Invalid email or password"));

		return org.springframework.security.core.userdetails.User
				.withUsername(user.getEmail())
				.password(user.getPasswordHash())
				.roles("USER")
				.build();
	}
}
