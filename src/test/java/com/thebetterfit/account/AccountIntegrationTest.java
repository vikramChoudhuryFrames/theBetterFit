package com.thebetterfit.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.thebetterfit.web.RateLimitFilter;
import com.thebetterfit.web.TraceIdFilter;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class AccountIntegrationTest {

	private static final Pattern CSRF_INPUT =
			Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"");

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

	@LocalServerPort
	private int port;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RateLimitFilter rateLimitFilter;

	@BeforeEach
	void resetState() {
		rateLimitFilter.clear();
		userRepository.deleteAll();
	}

	@Test
	void registerLoginDashboardAndLogoutFlow() throws Exception {
		HttpClient client = newClientWithCookies();
		String password = "correct-horse-battery-staple";

		assertThat(get(client, "/").statusCode()).isEqualTo(200);
		assertThat(get(client, "/login").statusCode()).isEqualTo(200);

		String registerCsrf = fetchCsrf(client, "/register");
		HttpResponse<String> registerRes = postForm(client, "/register",
				"email", "  Athlete@Example.COM ",
				"password", password,
				"_csrf", registerCsrf);
		assertThat(registerRes.statusCode()).isEqualTo(302);
		assertThat(registerRes.headers().firstValue("Location")).hasValue("/login?registered");

		User saved = userRepository.findByEmail("athlete@example.com").orElseThrow();
		assertThat(saved.getPasswordHash()).startsWith("$2");
		assertThat(saved.getPasswordHash()).isNotEqualTo(password);

		String loginCsrf = fetchCsrf(client, "/login");
		HttpResponse<String> loginRes = postForm(client, "/login",
				"username", "ATHLETE@example.com",
				"password", password,
				"_csrf", loginCsrf);
		assertThat(loginRes.statusCode()).isEqualTo(302);
		assertThat(loginRes.headers().firstValue("Location")).hasValue("/dashboard");

		HttpResponse<String> dashboardRes = get(client, "/dashboard");
		assertThat(dashboardRes.statusCode()).isEqualTo(200);
		assertThat(dashboardRes.body()).contains("athlete@example.com");

		String logoutCsrf = extractCsrf(dashboardRes.body());
		HttpResponse<String> logoutRes = postForm(client, "/logout", "_csrf", logoutCsrf);
		assertThat(logoutRes.statusCode()).isEqualTo(302);
		assertThat(logoutRes.headers().firstValue("Location")).hasValue("/login?logout");

		HttpResponse<String> afterLogout = get(client, "/dashboard");
		assertThat(afterLogout.statusCode()).isEqualTo(302);
		assertThat(afterLogout.headers().firstValue("Location")).hasValue("/login");
	}

	@Test
	void anonymousProtectedAndMissingPagesRedirectToLogin() throws Exception {
		HttpClient client = newClientWithCookies();

		HttpResponse<String> dashboardRes = get(client, "/dashboard");
		assertThat(dashboardRes.statusCode()).isEqualTo(302);
		assertThat(dashboardRes.headers().firstValue("Location")).hasValue("/login");

		HttpResponse<String> missingRes = get(client, "/does-not-exist");
		assertThat(missingRes.statusCode()).isEqualTo(302);
		assertThat(missingRes.headers().firstValue("Location")).hasValue("/login");
	}

	@Test
	void missingCsrfReturns403() throws Exception {
		HttpClient client = newClientWithCookies();

		assertThat(postForm(client, "/register",
				"email", "athlete@example.com",
				"password", "correct-horse-battery-staple").statusCode()).isEqualTo(403);

		assertThat(postForm(client, "/login",
				"username", "athlete@example.com",
				"password", "correct-horse-battery-staple").statusCode()).isEqualTo(403);

		assertThat(postForm(client, "/logout").statusCode()).isEqualTo(403);
	}

	@Test
	void duplicateEmailReturns409() throws Exception {
		HttpClient client = newClientWithCookies();
		String csrf1 = fetchCsrf(client, "/register");
		HttpResponse<String> first = postForm(client, "/register",
				"email", "athlete@example.com",
				"password", "correct-horse-battery-staple",
				"_csrf", csrf1);
		assertThat(first.statusCode()).isEqualTo(302);

		String csrf2 = fetchCsrf(client, "/register");
		HttpResponse<String> duplicate = postForm(client, "/register",
				"email", "  ATHLETE@Example.COM ",
				"password", "another-valid-password-123",
				"_csrf", csrf2);
		assertThat(duplicate.statusCode()).isEqualTo(409);
		assertThat(userRepository.count()).isEqualTo(1);
	}

	@Test
	void twoSimultaneousRegistrationsOnlyOneSucceeds() throws Exception {
		HttpClient client1 = newClientWithCookies();
		HttpClient client2 = newClientWithCookies();
		String csrf1 = fetchCsrf(client1, "/register");
		String csrf2 = fetchCsrf(client2, "/register");

		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch go = new CountDownLatch(1);

		Callable<Integer> task1 = () -> {
			ready.countDown();
			go.await();
			return postForm(client1, "/register",
					"email", "race@example.com",
					"password", "correct-horse-battery-staple",
					"_csrf", csrf1).statusCode();
		};
		Callable<Integer> task2 = () -> {
			ready.countDown();
			go.await();
			return postForm(client2, "/register",
					"email", "RACE@example.com",
					"password", "correct-horse-battery-staple",
					"_csrf", csrf2).statusCode();
		};

		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			Future<Integer> f1 = pool.submit(task1);
			Future<Integer> f2 = pool.submit(task2);
			ready.await();
			go.countDown();

			List<Integer> statuses = List.of(f1.get(), f2.get());
			assertThat(statuses).containsExactlyInAnyOrder(302, 409);
		}

		assertThat(userRepository.count()).isEqualTo(1);
	}

	@Test
	void rateLimitReturns429After10AuthPosts() throws Exception {
		HttpClient client = newClientWithCookies();
		String csrf = fetchCsrf(client, "/login");

		for (int i = 0; i < 10; i++) {
			HttpResponse<String> res = postForm(client, "/login",
					"username", "nobody@example.com",
					"password", "wrong-password-12345",
					"_csrf", csrf);
			assertThat(res.statusCode()).isEqualTo(302);
		}

		HttpResponse<String> blocked = postForm(client, "/login",
				"username", "nobody@example.com",
				"password", "wrong-password-12345",
				"_csrf", csrf);
		assertThat(blocked.statusCode()).isEqualTo(429);
	}

	@Test
	void oversizedFormIsRejected() throws Exception {
		HttpClient client = newClientWithCookies();
		String csrf = fetchCsrf(client, "/register");
		String oversizedPadding = "x".repeat(20_000);

		HttpResponse<String> res = postForm(client, "/register",
				"email", "oversized@example.com",
				"password", "correct-horse-battery-staple",
				"extra", oversizedPadding,
				"_csrf", csrf);

		assertThat(res.statusCode()).isGreaterThanOrEqualTo(400);
		assertThat(userRepository.count()).isZero();
	}

	@Test
	void errorPagesAreSafeAndIncludeTraceId() throws Exception {
		HttpClient client = newClientWithCookies();
		String password = "correct-horse-battery-staple";

		String registerCsrf = fetchCsrf(client, "/register");
		assertThat(postForm(client, "/register",
				"email", "athlete@example.com",
				"password", password,
				"_csrf", registerCsrf).statusCode()).isEqualTo(302);

		String loginCsrf = fetchCsrf(client, "/login");
		assertThat(postForm(client, "/login",
				"username", "athlete@example.com",
				"password", password,
				"_csrf", loginCsrf).statusCode()).isEqualTo(302);

		HttpResponse<String> notFound = get(client, "/does-not-exist");
		assertThat(notFound.statusCode()).isEqualTo(404);
		String traceId = notFound.headers().firstValue(TraceIdFilter.TRACE_ID_HEADER).orElse("");
		assertThat(traceId).isNotBlank();
		assertThat(notFound.body()).contains("Something went wrong");
		assertThat(notFound.body()).contains(traceId);
		assertThat(notFound.body()).doesNotContain("Exception", "at com.thebetterfit", "postgresql");

		HttpResponse<String> errorPage = get(client, "/error");
		assertThat(errorPage.statusCode()).isEqualTo(500);
		String errorTraceId = errorPage.headers().firstValue(TraceIdFilter.TRACE_ID_HEADER).orElse("");
		assertThat(errorTraceId).isNotBlank();
		assertThat(errorPage.body()).contains("Something went wrong");
		assertThat(errorPage.body()).contains(errorTraceId);
		assertThat(errorPage.body()).doesNotContain("Exception", "at com.thebetterfit", "postgresql");
	}

	private HttpClient newClientWithCookies() {
		return HttpClient.newBuilder()
				.cookieHandler(new CookieManager())
				.followRedirects(HttpClient.Redirect.NEVER)
				.build();
	}

	private String url(String path) {
		return "http://localhost:" + port + path;
	}

	private HttpResponse<String> get(HttpClient client, String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url(path)))
				.GET()
				.build();
		return client.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> postForm(HttpClient client, String path, String... keyValues) throws Exception {
		StringBuilder body = new StringBuilder();
		for (int i = 0; i < keyValues.length; i += 2) {
			if (i > 0) {
				body.append('&');
			}
			body.append(URLEncoder.encode(keyValues[i], StandardCharsets.UTF_8))
					.append('=')
					.append(URLEncoder.encode(keyValues[i + 1], StandardCharsets.UTF_8));
		}
		HttpRequest request = HttpRequest.newBuilder(URI.create(url(path)))
				.header("Content-Type", "application/x-www-form-urlencoded")
				.POST(HttpRequest.BodyPublishers.ofString(body.toString()))
				.build();
		return client.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private String fetchCsrf(HttpClient client, String path) throws Exception {
		HttpResponse<String> res = get(client, path);
		assertThat(res.statusCode()).isEqualTo(200);
		return extractCsrf(res.body());
	}

	private static String extractCsrf(String html) {
		Matcher matcher = CSRF_INPUT.matcher(html);
		assertThat(matcher.find()).as("CSRF hidden input in HTML").isTrue();
		return matcher.group(1);
	}
}
