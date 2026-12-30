package com.thebetterfit.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Assigns a server-generated trace ID to every request for log correlation and error pages.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

	public static final String TRACE_ID_ATTRIBUTE = TraceIdFilter.class.getName() + ".TRACE_ID";
	public static final String MDC_KEY = "traceId";
	public static final String TRACE_ID_HEADER = "X-Trace-Id";

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		String traceId = UUID.randomUUID().toString();
		request.setAttribute(TRACE_ID_ATTRIBUTE, traceId);
		response.setHeader(TRACE_ID_HEADER, traceId);
		MDC.put(MDC_KEY, traceId);
		try {
			filterChain.doFilter(request, response);
		} finally {
			MDC.remove(MDC_KEY);
		}
	}

	public static String getOrCreateTraceId(HttpServletRequest request) {
		Object existing = request.getAttribute(TRACE_ID_ATTRIBUTE);
		if (existing instanceof String id && !id.isBlank()) {
			return id;
		}
		String mdcId = MDC.get(MDC_KEY);
		if (mdcId != null && !mdcId.isBlank()) {
			return mdcId;
		}
		String generated = UUID.randomUUID().toString();
		request.setAttribute(TRACE_ID_ATTRIBUTE, generated);
		return generated;
	}
}
