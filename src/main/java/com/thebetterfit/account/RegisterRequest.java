package com.thebetterfit.account;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;

/**
 * Input DTO for user registration, enforcing email and BCrypt password constraints.
 */
public class RegisterRequest {

	public static final int MAX_EMAIL_LENGTH = 254;
	public static final int MIN_PASSWORD_LENGTH = 15;
	public static final int MAX_PASSWORD_UTF8_BYTES = 72;

	@NotBlank(message = "Email is required")
	@Email(message = "Enter a valid email address")
	@Size(max = MAX_EMAIL_LENGTH, message = "Email must be at most 254 characters")
	private String email;

	@NotBlank(message = "Password is required")
	@Size(min = MIN_PASSWORD_LENGTH, message = "Password must be at least 15 characters")
	private String password;

	public RegisterRequest() {
	}

	public RegisterRequest(String email, String password) {
		setEmail(email);
		this.password = password;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email == null ? null : email.trim();
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	@AssertTrue(message = "Password must be at most 72 bytes")
	public boolean isPasswordWithinUtf8ByteLimit() {
		if (password == null) {
			return true;
		}
		return password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_UTF8_BYTES;
	}
}
