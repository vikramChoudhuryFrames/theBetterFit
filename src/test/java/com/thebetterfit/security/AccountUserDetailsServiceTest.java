package com.thebetterfit.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.thebetterfit.account.User;
import com.thebetterfit.account.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class AccountUserDetailsServiceTest {

	@Mock
	private UserRepository userRepository;

	private AccountUserDetailsService userDetailsService;

	@BeforeEach
	void setUp() {
		userDetailsService = new AccountUserDetailsService(userRepository);
	}

	@Test
	void loadUserByUsernameNormalizesEmailAndReturnsUserDetails() {
		User user = new User("user@example.com", "$2a$10$abcdefghijklmnopqrstuv");
		when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));

		UserDetails details = userDetailsService.loadUserByUsername("  USER@Example.COM  ");

		assertThat(details.getUsername()).isEqualTo("user@example.com");
		assertThat(details.getPassword()).isEqualTo("$2a$10$abcdefghijklmnopqrstuv");
		assertThat(details.getAuthorities())
				.extracting("authority")
				.containsExactly("ROLE_USER");
	}

	@Test
	void loadUserByUsernameThrowsWhenNotFound() {
		when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> userDetailsService.loadUserByUsername("missing@example.com"))
				.isInstanceOf(UsernameNotFoundException.class);
	}
}
