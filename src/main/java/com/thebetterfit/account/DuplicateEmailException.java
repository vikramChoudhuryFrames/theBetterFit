package com.thebetterfit.account;

/**
 * Thrown when a registration attempts to use an email address that already exists.
 */
public class DuplicateEmailException extends RuntimeException {

	public DuplicateEmailException() {
		super("An account with this email already exists.");
	}

	public DuplicateEmailException(Throwable cause) {
		super("An account with this email already exists.", cause);
	}
}
