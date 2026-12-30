package com.thebetterfit.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {

	private static final class MutableClock extends Clock {
		private Instant current;

		MutableClock(Instant initial) {
			this.current = initial;
		}

		void advanceSeconds(long seconds) {
			this.current = this.current.plusSeconds(seconds);
		}

		@Override
		public ZoneOffset getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(java.time.ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return current;
		}
	}

	@Test
	void allowsUpTo10AuthPostsPerMinutePerIpThenReturns429() throws Exception {
		MutableClock clock = new MutableClock(Instant.parse("2026-12-30T10:00:00Z"));
		RateLimitFilter filter = new RateLimitFilter(clock);
		AtomicInteger downstreamCalls = new AtomicInteger();
		FilterChain chain = (req, res) -> downstreamCalls.incrementAndGet();

		for (int i = 0; i < 10; i++) {
			MockHttpServletRequest req = authPost("/login", "192.0.2.10");
			MockHttpServletResponse res = new MockHttpServletResponse();
			filter.doFilter(req, res, chain);
			assertThat(res.getStatus()).isEqualTo(200);
		}

		MockHttpServletRequest blockedReq = authPost("/register", "192.0.2.10");
		MockHttpServletResponse blockedRes = new MockHttpServletResponse();
		filter.doFilter(blockedReq, blockedRes, chain);

		assertThat(blockedRes.getStatus()).isEqualTo(429);
		assertThat(blockedRes.getHeader("Retry-After")).isEqualTo("60");
		assertThat(downstreamCalls.get()).isEqualTo(10);

		// Different IP is unaffected
		MockHttpServletRequest otherIpReq = authPost("/login", "192.0.2.20");
		MockHttpServletResponse otherIpRes = new MockHttpServletResponse();
		filter.doFilter(otherIpReq, otherIpRes, chain);
		assertThat(otherIpRes.getStatus()).isEqualTo(200);
		assertThat(downstreamCalls.get()).isEqualTo(11);
	}

	@Test
	void doesNotRateLimitGetRequests() throws Exception {
		MutableClock clock = new MutableClock(Instant.parse("2026-12-30T10:00:00Z"));
		RateLimitFilter filter = new RateLimitFilter(clock);
		AtomicInteger downstreamCalls = new AtomicInteger();
		FilterChain chain = (req, res) -> downstreamCalls.incrementAndGet();

		for (int i = 0; i < 15; i++) {
			MockHttpServletRequest req = new MockHttpServletRequest("GET", "/login");
			req.setServletPath("/login");
			req.setRemoteAddr("192.0.2.10");
			MockHttpServletResponse res = new MockHttpServletResponse();
			filter.doFilter(req, res, chain);
			assertThat(res.getStatus()).isEqualTo(200);
		}

		assertThat(downstreamCalls.get()).isEqualTo(15);
		assertThat(filter.trackedIpCount()).isZero();
	}

	@Test
	void expiresOldEntriesAfterWindowElapses() throws Exception {
		MutableClock clock = new MutableClock(Instant.parse("2026-12-30T10:00:00Z"));
		RateLimitFilter filter = new RateLimitFilter(clock);
		FilterChain chain = (req, res) -> {};

		for (int i = 0; i < 10; i++) {
			filter.doFilter(authPost("/login", "192.0.2.10"), new MockHttpServletResponse(), chain);
		}
		assertThat(filter.trackedIpCount()).isEqualTo(1);

		clock.advanceSeconds(61);
		filter.cleanupExpired(clock.millis());
		assertThat(filter.trackedIpCount()).isZero();

		MockHttpServletResponse afterExpiry = new MockHttpServletResponse();
		filter.doFilter(authPost("/login", "192.0.2.10"), afterExpiry, chain);
		assertThat(afterExpiry.getStatus()).isEqualTo(200);
	}

	private static MockHttpServletRequest authPost(String path, String ip) {
		MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
		req.setServletPath(path);
		req.setRemoteAddr(ip);
		return req;
	}
}
