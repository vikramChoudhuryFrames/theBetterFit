package com.thebetterfit.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.sql.SQLException;
import java.util.Set;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

	private static Validator validator;

	@Mock
	private UserRepository userRepository;

	private PasswordEncoder passwordEncoder;
	private RegistrationService registrationService;

	@BeforeAll
	static void setUpValidator() {
		validator = Validation.buildDefaultValidatorFactory().getValidator();
	}

	@BeforeEach
	void setUp() {
		passwordEncoder = new BCryptPasswordEncoder();
		registrationService = new RegistrationService(userRepository, passwordEncoder);
	}

	@Test
	void registerNormalizesEmailAndHashesPassword() {
		String rawPassword = "correct-horse-battery-staple";
		RegisterRequest request = new RegisterRequest("  User.Name@Example.COM  ", rawPassword);

		when(userRepository.existsByEmail("user.name@example.com")).thenReturn(false);
		when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

		User saved = registrationService.register(request);

		ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
		verify(userRepository).saveAndFlush(captor.capture());
		User persisted = captor.getValue();

		assertThat(saved.getEmail()).isEqualTo("user.name@example.com");
		assertThat(persisted.getEmail()).isEqualTo("user.name@example.com");
		assertThat(persisted.getPasswordHash()).isNotEqualTo(rawPassword);
		assertThat(persisted.getPasswordHash()).startsWith("$2");
		assertThat(passwordEncoder.matches(rawPassword, persisted.getPasswordHash())).isTrue();
	}

	@Test
	void registerThrowsDuplicateEmailWhenNormalizedEmailExists() {
		RegisterRequest request = new RegisterRequest("USER@example.com", "correct-horse-battery-staple");
		when(userRepository.existsByEmail("user@example.com")).thenReturn(true);

		assertThatThrownBy(() -> registrationService.register(request))
				.isInstanceOf(DuplicateEmailException.class);

		verify(userRepository, never()).saveAndFlush(any(User.class));
	}

	@Test
	void registerTranslatesUniqueEmailConstraintRaceToDuplicateEmail() {
		RegisterRequest request = new RegisterRequest("user@example.com", "correct-horse-battery-staple");
		when(userRepository.existsByEmail("user@example.com")).thenReturn(false);

		ConstraintViolationException hibernateCve = new ConstraintViolationException(
				"could not execute statement",
				new SQLException("duplicate key value violates unique constraint \"uq_users_email\""),
				"uq_users_email");
		when(userRepository.saveAndFlush(any(User.class)))
				.thenThrow(new DataIntegrityViolationException("constraint violation", hibernateCve));

		assertThatThrownBy(() -> registrationService.register(request))
				.isInstanceOf(DuplicateEmailException.class);
	}

	@Test
	void registerRethrowsNonEmailIntegrityErrors() {
		RegisterRequest request = new RegisterRequest("user@example.com", "correct-horse-battery-staple");
		when(userRepository.existsByEmail("user@example.com")).thenReturn(false);

		ConstraintViolationException otherConstraint = new ConstraintViolationException(
				"could not execute statement",
				new SQLException("new row violates check constraint \"chk_users_email_lowercase\""),
				"chk_users_email_lowercase");
		DataIntegrityViolationException integrityError =
				new DataIntegrityViolationException("constraint violation", otherConstraint);
		when(userRepository.saveAndFlush(any(User.class))).thenThrow(integrityError);

		assertThatThrownBy(() -> registrationService.register(request))
				.isSameAs(integrityError);
	}

	@Test
	void validationAcceptsValidEmailAndBoundaryPasswords() {
		RegisterRequest minValid = new RegisterRequest("  valid@example.com ", "a".repeat(15));
		RegisterRequest maxBytesValid = new RegisterRequest("valid@example.com", "a".repeat(72));

		assertThat(validator.validate(minValid)).isEmpty();
		assertThat(validator.validate(maxBytesValid)).isEmpty();
	}

	@Test
	void validationRejectsInvalidOrTooLongEmail() {
		RegisterRequest invalidFormat = new RegisterRequest("not-an-email", "a".repeat(15));
		RegisterRequest blankEmail = new RegisterRequest("   ", "a".repeat(15));
		String longEmail = "a".repeat(243) + "@example.com"; // 255 chars
		RegisterRequest tooLongEmail = new RegisterRequest(longEmail, "a".repeat(15));

		assertThat(validator.validate(invalidFormat)).isNotEmpty();
		assertThat(validator.validate(blankEmail)).isNotEmpty();
		assertThat(validator.validate(tooLongEmail)).isNotEmpty();
	}

	@Test
	void validationRejectsTooShortOrOver72Utf8BytePassword() {
		RegisterRequest tooShort = new RegisterRequest("user@example.com", "a".repeat(14));
		RegisterRequest tooLongAscii = new RegisterRequest("user@example.com", "a".repeat(73));
		// 19 4-byte emoji = 19 chars (< 72 chars) but 76 UTF-8 bytes (> 72 bytes)
		RegisterRequest tooLongMultiByte = new RegisterRequest("user@example.com", "\uD83D\uDE00".repeat(19));

		Set<ConstraintViolation<RegisterRequest>> shortViolations = validator.validate(tooShort);
		Set<ConstraintViolation<RegisterRequest>> asciiViolations = validator.validate(tooLongAscii);
		Set<ConstraintViolation<RegisterRequest>> multiByteViolations = validator.validate(tooLongMultiByte);

		assertThat(shortViolations).isNotEmpty();
		assertThat(asciiViolations).isNotEmpty();
		assertThat(multiByteViolations).isNotEmpty();
	}
}
