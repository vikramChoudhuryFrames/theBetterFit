package com.thebetterfit.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Renders the generic error page for container-dispatched errors without exposing internal details.
 */
@Controller
public class AppErrorController implements ErrorController {

	@RequestMapping("/error")
	public String handleError(
			HttpServletRequest request,
			HttpServletResponse response,
			Model model) {
		int statusCode = resolveStatusCode(request);
		String traceId = TraceIdFilter.getOrCreateTraceId(request);

		response.setStatus(statusCode);
		model.addAttribute("traceId", traceId);
		model.addAttribute("status", statusCode);
		return "error";
	}

	private static int resolveStatusCode(HttpServletRequest request) {
		Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
		if (status instanceof Integer code && code >= 400 && code <= 599) {
			return code;
		}
		if (status instanceof String text) {
			try {
				int code = Integer.parseInt(text);
				if (code >= 400 && code <= 599) {
					return code;
				}
			} catch (NumberFormatException ignored) {
				// Fall back to 500
			}
		}
		return HttpStatus.INTERNAL_SERVER_ERROR.value();
	}
}
