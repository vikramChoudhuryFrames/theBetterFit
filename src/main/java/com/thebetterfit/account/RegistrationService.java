package com.thebetterfit.account;

import java.util.Locale;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles user registration: email normalization, duplicate detection, and password hashing.
 */
@Service
public class RegistrationService {

	private static final String EMAIL_UNIQUE_CONSTRAINT = "uq_users_email";

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	public RegistrationService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional
	public User register(RegisterRequest request) {
		String normalizedEmail = normalizeEmail(request.getEmail());

		if (userRepository.existsByEmail(normalizedEmail)) {
			throw new DuplicateEmailException();
		}

		String passwordHash = passwordEncoder.encode(request.getPassword());
		try {
			return userRepository.saveAndFlush(new User(normalizedEmail, passwordHash));
		} catch (DataIntegrityViolationException ex) {
			if (isUniqueEmailViolation(ex)) {
				throw new DuplicateEmailException(ex);
			}
			throw ex;
		}
	}

	public static String normalizeEmail(String email) {
		if (email == null) {
			return "";
		}
		return email.trim().toLowerCase(Locale.ROOT);
	}

	private static boolean isUniqueEmailViolation(DataIntegrityViolationException ex) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			if (cause instanceof ConstraintViolationException cve
					&& EMAIL_UNIQUE_CONSTRAINT.equalsIgnoreCase(cve.getConstraintName())) {
				return true;
			}
			String message = cause.getMessage();
			if (message != null && message.toLowerCase(Locale.ROOT).contains(EMAIL_UNIQUE_CONSTRAINT)) {
				return true;
			}
		}
		return false;
	}
}
