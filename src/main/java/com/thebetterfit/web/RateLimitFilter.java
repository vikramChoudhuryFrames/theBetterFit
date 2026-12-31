package com.thebetterfit.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * In-memory per-IP rate limiter for authentication POST endpoints (10 requests per minute).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RateLimitFilter extends OncePerRequestFilter {

	static final int MAX_REQUESTS_PER_WINDOW = 10;
	static final Duration WINDOW = Duration.ofMinutes(1);
	private static final Set<String> RATE_LIMITED_PATHS = Set.of("/login", "/register");

	private final Clock clock;
	private final ConcurrentHashMap<String, Deque<Long>> requestsByIp = new ConcurrentHashMap<>();
	private final AtomicLong lastCleanupMillis;

	@Autowired
	public RateLimitFilter() {
		this(Clock.systemUTC());
	}

	RateLimitFilter(Clock clock) {
		this.clock = clock;
		this.lastCleanupMillis = new AtomicLong(clock.millis());
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		if (!isRateLimitedRequest(request)) {
			filterChain.doFilter(request, response);
			return;
		}

		long now = clock.millis();
		evictExpiredEntriesIfDue(now);

		String clientIp = request.getRemoteAddr();
		if (!tryAcquire(clientIp, now)) {
			response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
			response.setHeader("Retry-After", String.valueOf(WINDOW.toSeconds()));
			response.setContentType("text/plain;charset=UTF-8");
			response.getWriter().write("Too many requests. Please try again later.");
			return;
		}

		filterChain.doFilter(request, response);
	}

	private static boolean isRateLimitedRequest(HttpServletRequest request) {
		if (!"POST".equalsIgnoreCase(request.getMethod())) {
			return false;
		}
		String path = request.getServletPath();
		if (path == null || path.isEmpty()) {
			path = request.getRequestURI();
		}
		return RATE_LIMITED_PATHS.contains(path);
	}

	private boolean tryAcquire(String clientIp, long now) {
		long cutoff = now - WINDOW.toMillis();
		Deque<Long> timestamps = requestsByIp.computeIfAbsent(clientIp, ignored -> new ArrayDeque<>());
		synchronized (timestamps) {
			pruneOlderThan(timestamps, cutoff);
			if (timestamps.size() >= MAX_REQUESTS_PER_WINDOW) {
				return false;
			}
			timestamps.addLast(now);
			return true;
		}
	}

	private void evictExpiredEntriesIfDue(long now) {
		long lastCleanup = lastCleanupMillis.get();
		long windowMillis = WINDOW.toMillis();
		if (now - lastCleanup < windowMillis) {
			return;
		}
		if (lastCleanupMillis.compareAndSet(lastCleanup, now)) {
			cleanupExpired(now);
		}
	}

	void cleanupExpired(long now) {
		long cutoff = now - WINDOW.toMillis();
		for (String ip : requestsByIp.keySet()) {
			requestsByIp.computeIfPresent(ip, (ignored, timestamps) -> {
				synchronized (timestamps) {
					pruneOlderThan(timestamps, cutoff);
					return timestamps.isEmpty() ? null : timestamps;
				}
			});
		}
	}

	int trackedIpCount() {
		return requestsByIp.size();
	}

	public void clear() {
		requestsByIp.clear();
		lastCleanupMillis.set(clock.millis());
	}

	private static void pruneOlderThan(Deque<Long> timestamps, long cutoff) {
		while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
			timestamps.pollFirst();
		}
	}
}
