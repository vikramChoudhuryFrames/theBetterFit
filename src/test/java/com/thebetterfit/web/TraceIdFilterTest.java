package com.thebetterfit.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TraceIdFilterTest {

	private final TraceIdFilter filter = new TraceIdFilter();

	@Test
	void setsTraceIdInRequestResponseAndMdcThenClearsMdc() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();
		AtomicReference<String> mdcInsideChain = new AtomicReference<>();

		FilterChain chain = (req, res) -> mdcInsideChain.set(MDC.get(TraceIdFilter.MDC_KEY));

		filter.doFilter(request, response, chain);

		String attributeId = (String) request.getAttribute(TraceIdFilter.TRACE_ID_ATTRIBUTE);
		String headerId = response.getHeader(TraceIdFilter.TRACE_ID_HEADER);

		assertThat(attributeId).isNotBlank();
		assertThat(headerId).isEqualTo(attributeId);
		assertThat(mdcInsideChain.get()).isEqualTo(attributeId);
		assertThat(MDC.get(TraceIdFilter.MDC_KEY)).isNull();
	}

	@Test
	void clearsMdcWhenDownstreamThrows() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();

		FilterChain failingChain = (req, res) -> {
			throw new IllegalStateException("boom");
		};

		assertThatThrownBy(() -> filter.doFilter(request, response, failingChain))
				.isInstanceOf(IllegalStateException.class);
		assertThat(MDC.get(TraceIdFilter.MDC_KEY)).isNull();
	}
}
