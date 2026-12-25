package dev.myatlas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A browser for the web sign-in tests: follows nothing by itself, keeps the application's cookies (including
 * {@code Secure} ones, which a real browser sends to {@code localhost} as well) and resolves relative
 * {@code Location} headers the way a browser does.
 */
public final class TestBrowser {

	private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

	private final URI base;

	private final Map<String, String> cookies = new LinkedHashMap<>();

	public TestBrowser(String base) {
		this.base = URI.create(base);
	}

	public Map<String, String> cookies() {
		return cookies;
	}

	public String cookie(String name) {
		return cookies.get(name);
	}

	public HttpResponse<String> get(String url, String... headers) {
		return send(HttpRequest.newBuilder(base.resolve(url)).GET(), headers);
	}

	public HttpResponse<String> post(String url, String... headers) {
		return send(HttpRequest.newBuilder(base.resolve(url)).POST(HttpRequest.BodyPublishers.noBody()), headers);
	}

	/** Follows one redirect of the given response. */
	public HttpResponse<String> follow(HttpResponse<String> response) {
		return get(location(response).toString());
	}

	/**
	 * Follows redirects through the application's API and the provider (on {@code 127.0.0.1}) and returns the first
	 * response that is no redirect or that leaves for an SPA page.
	 */
	public HttpResponse<String> followAll(HttpResponse<String> response) {
		HttpResponse<String> current = response;
		for (int i = 0; i < 10 && isRedirect(current); i++) {
			URI next = location(current);
			boolean api = base.getHost().equals(next.getHost()) && next.getPath().startsWith("/api/");
			if (!api && !"127.0.0.1".equals(next.getHost())) {
				return current;
			}
			current = get(next.toString());
		}
		return current;
	}

	/** The redirect target of a response, resolved against the request URI. */
	public static URI location(HttpResponse<String> response) {
		String location = response.headers().firstValue("Location").orElseThrow(
				() -> new AssertionError("No Location header; status " + response.statusCode()));
		return response.uri().resolve(location);
	}

	public static boolean isRedirect(HttpResponse<String> response) {
		return response.statusCode() >= 300 && response.statusCode() < 400;
	}

	/** {@code Set-Cookie} headers of a response. */
	public static List<String> setCookies(HttpResponse<String> response) {
		return response.headers().allValues("Set-Cookie");
	}

	private HttpResponse<String> send(HttpRequest.Builder request, String... headers) {
		URI uri = request.build().uri();
		boolean application = uri.getHost().equals(base.getHost()) && uri.getPort() == base.getPort();
		for (int i = 0; i + 1 < headers.length; i += 2) {
			request.header(headers[i], headers[i + 1]);
		}
		if (application && !cookies.isEmpty()) {
			List<String> pairs = new ArrayList<>();
			cookies.forEach((name, value) -> pairs.add(name + "=" + value));
			request.header("Cookie", String.join("; ", pairs));
		}
		try {
			HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
			if (application) {
				setCookies(response).forEach(this::store);
			}
			return response;
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

	private void store(String setCookie) {
		String[] parts = setCookie.split(";");
		int eq = parts[0].indexOf('=');
		String name = parts[0].substring(0, eq).strip();
		String value = parts[0].substring(eq + 1).strip();
		boolean expired = false;
		for (int i = 1; i < parts.length; i++) {
			String attribute = parts[i].strip().toLowerCase();
			if (attribute.equals("max-age=0") || attribute.startsWith("expires=thu, 01 jan 1970")) {
				expired = true;
			}
		}
		if (expired || value.isEmpty()) {
			cookies.remove(name);
		}
		else {
			cookies.put(name, value);
		}
	}

}
