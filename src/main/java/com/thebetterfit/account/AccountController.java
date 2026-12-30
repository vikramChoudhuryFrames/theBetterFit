package com.thebetterfit.account;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Handles public landing, registration, login, and protected dashboard pages.
 */
@Controller
public class AccountController {

	private final RegistrationService registrationService;

	public AccountController(RegistrationService registrationService) {
		this.registrationService = registrationService;
	}

	@GetMapping("/")
	public String index() {
		return "index";
	}

	@GetMapping("/login")
	public String login() {
		return "login";
	}

	@GetMapping("/register")
	public String showRegister(Model model) {
		if (!model.containsAttribute("registerRequest")) {
			model.addAttribute("registerRequest", new RegisterRequest());
		}
		return "register";
	}

	@PostMapping("/register")
	public String register(
			@Valid @ModelAttribute("registerRequest") RegisterRequest registerRequest,
			BindingResult bindingResult,
			HttpServletResponse response) {
		if (bindingResult.hasErrors()) {
			response.setStatus(HttpStatus.BAD_REQUEST.value());
			return "register";
		}

		try {
			registrationService.register(registerRequest);
		} catch (DuplicateEmailException ex) {
			bindingResult.rejectValue("email", "duplicate", "An account with this email already exists.");
			response.setStatus(HttpStatus.CONFLICT.value());
			return "register";
		}

		return "redirect:/login?registered";
	}

	@GetMapping("/dashboard")
	public String dashboard(@AuthenticationPrincipal UserDetails userDetails, Model model) {
		model.addAttribute("email", userDetails.getUsername());
		return "dashboard";
	}
}
