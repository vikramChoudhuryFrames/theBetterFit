package com.thebetterfit.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.thebetterfit.account.AccountController;
import com.thebetterfit.account.RegisterRequest;
import com.thebetterfit.account.RegistrationService;
import com.thebetterfit.security.SecurityConfig;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest({AccountController.class, AppErrorController.class})
@Import({SecurityConfig.class, TraceIdFilter.class, GlobalExceptionHandler.class})
class ErrorHandlingTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private RegistrationService registrationService;

	@Test
	void databaseFailureRendersGenericErrorWithTraceIdAndNoInternalDetails() throws Exception {
		when(registrationService.register(any(RegisterRequest.class)))
				.thenThrow(new DataAccessResourceFailureException(
						"FATAL: password authentication failed for jdbc:postgresql://db-internal/thebetterfit"));

		MvcResult result = mockMvc.perform(post("/register")
						.with(csrf())
						.param("email", "athlete@example.com")
						.param("password", "correct-horse-battery-staple"))
				.andExpect(status().isInternalServerError())
				.andExpect(view().name("error"))
				.andExpect(header().exists(TraceIdFilter.TRACE_ID_HEADER))
				.andExpect(content().string(containsString("Something went wrong")))
				.andExpect(content().string(not(containsString("postgresql"))))
				.andExpect(content().string(not(containsString("db-internal"))))
				.andExpect(content().string(not(containsString("DataAccessResourceFailureException"))))
				.andReturn();

		String traceId = result.getResponse().getHeader(TraceIdFilter.TRACE_ID_HEADER);
		org.assertj.core.api.Assertions.assertThat(traceId).isNotBlank();
		org.assertj.core.api.Assertions.assertThat(result.getResponse().getContentAsString()).contains(traceId);
	}

	@Test
	void errorEndpointRendersGenericErrorPageWithTraceId() throws Exception {
		MvcResult result = mockMvc.perform(get("/error")
						.requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404))
				.andExpect(status().isNotFound())
				.andExpect(view().name("error"))
				.andExpect(header().exists(TraceIdFilter.TRACE_ID_HEADER))
				.andExpect(content().string(containsString("Something went wrong")))
				.andReturn();

		String traceId = result.getResponse().getHeader(TraceIdFilter.TRACE_ID_HEADER);
		org.assertj.core.api.Assertions.assertThat(result.getResponse().getContentAsString()).contains(traceId);
	}
}
