package com.thebetterfit.account;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.thebetterfit.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AccountController.class)
@Import(SecurityConfig.class)
class AccountControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private RegistrationService registrationService;

	@Test
	void publicPagesReturn200() throws Exception {
		mockMvc.perform(get("/")).andExpect(status().isOk());
		mockMvc.perform(get("/login")).andExpect(status().isOk());
		mockMvc.perform(get("/register")).andExpect(status().isOk());
	}

	@Test
	void dashboardRedirectsAnonymousUserToLogin() throws Exception {
		mockMvc.perform(get("/dashboard"))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	@WithMockUser(username = "athlete@example.com")
	void dashboardRendersAuthenticatedUsersEmail() throws Exception {
		mockMvc.perform(get("/dashboard"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("athlete@example.com")));
	}

	@Test
	void postRegisterValidRedirectsToLoginRegistered() throws Exception {
		when(registrationService.register(any(RegisterRequest.class)))
				.thenReturn(new User("athlete@example.com", "hash"));

		mockMvc.perform(post("/register")
						.with(csrf())
						.param("email", "athlete@example.com")
						.param("password", "correct-horse-battery-staple"))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login?registered"));
	}

	@Test
	void postRegisterInvalidReturns400() throws Exception {
		mockMvc.perform(post("/register")
						.with(csrf())
						.param("email", "bad-email")
						.param("password", "short"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void postRegisterDuplicateReturns409() throws Exception {
		when(registrationService.register(any(RegisterRequest.class)))
				.thenThrow(new DuplicateEmailException());

		mockMvc.perform(post("/register")
						.with(csrf())
						.param("email", "athlete@example.com")
						.param("password", "correct-horse-battery-staple"))
				.andExpect(status().isConflict());
	}

	@Test
	void postRegisterWithoutCsrfReturns403() throws Exception {
		mockMvc.perform(post("/register")
						.param("email", "athlete@example.com")
						.param("password", "correct-horse-battery-staple"))
				.andExpect(status().isForbidden());
	}
}
