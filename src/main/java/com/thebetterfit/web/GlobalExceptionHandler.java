package com.thebetterfit.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Central exception handler that logs full details with a trace ID and renders a generic error page.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
	public void rethrowSecurityExceptions(Exception ex) throws Exception {
		throw ex;
	}

	@ExceptionHandler(NoResourceFoundException.class) //404 error handler
	public String handleNotFound(
			NoResourceFoundException ex,
			HttpServletRequest request,
			HttpServletResponse response,
			Model model) {
		String traceId = TraceIdFilter.getOrCreateTraceId(request);
		log.warn("Resource not found [traceId={}, path={}]", traceId, request.getRequestURI());
		response.setStatus(HttpStatus.NOT_FOUND.value());
		model.addAttribute("traceId", traceId);
		model.addAttribute("status", HttpStatus.NOT_FOUND.value());
		return "error";
	}

	@ExceptionHandler(Exception.class)
	public String handleUnexpectedException(
			Exception ex,
			HttpServletRequest request,
			HttpServletResponse response,
			Model model) {
		String traceId = TraceIdFilter.getOrCreateTraceId(request);
		log.error("Unhandled request error [traceId={}]", traceId, ex);
		response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
		model.addAttribute("traceId", traceId);
		model.addAttribute("status", HttpStatus.INTERNAL_SERVER_ERROR.value());
		return "error";
	}
}
