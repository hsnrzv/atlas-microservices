package dev.myatlas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.nimbusds.jose.util.JSONObjectUtils;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * A minimal OIDC provider for the web sign-in tests (bff-session.md §6): discovery, JWKS, an authorization endpoint
 * that signs the user in at once (or answers with an error), and a token endpoint that checks the client secret, the
 * single-use code, the {@code redirect_uri} and the PKCE verifier before issuing an ID token signed by {@link TestJwt}.
 * One instance per JVM on {@code 127.0.0.1}; tests configure the next sign-in and inspect the recorded requests.
 */
public final class StubOidcProvider {

	public static final String CLIENT_ID = "atlas-web";

	public static final String CLIENT_SECRET = "atlas-web-secret";

	public static final String ACCESS_TOKEN_PREFIX = "stub-access-";

	public static final String REFRESH_TOKEN_PREFIX = "stub-refresh-";

	private static StubOidcProvider instance;

	private final HttpServer server;

	private final String issuer;

	private final Map<String, Grant> codes = new ConcurrentHashMap<>();

	private final List<Map<String, String>> authorizeRequests = new CopyOnWriteArrayList<>();

	private final List<Map<String, String>> tokenRequests = new CopyOnWriteArrayList<>();

	private volatile Map<String, Object> nextClaims = Map.of();

	private volatile String authorizeError;

	private volatile String tokenError;

	private volatile String tokenErrorDescription;

	private volatile String lastIdToken;

	private volatile String lastCode;

	private StubOidcProvider() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		issuer = "http://127.0.0.1:" + server.getAddress().getPort();
		server.createContext("/.well-known/openid-configuration", this::discovery);
		server.createContext("/jwks", exchange -> send(exchange, 200, TestJwt.jwkSetJson()));
		server.createContext("/authorize", this::authorize);
		server.createContext("/token", this::token);
		server.start();
	}

	public static synchronized StubOidcProvider instance() {
		if (instance == null) {
			try {
				instance = new StubOidcProvider();
			}
			catch (IOException ex) {
				throw new UncheckedIOException(ex);
			}
		}
		return instance;
	}

	public String issuer() {
		return issuer;
	}

	/** Forgets recorded requests and returns to signing in successfully. */
	public void reset() {
		authorizeRequests.clear();
		tokenRequests.clear();
		nextClaims = Map.of();
		authorizeError = null;
		tokenError = null;
		tokenErrorDescription = null;
		lastIdToken = null;
		lastCode = null;
	}

	/** Claims of the next ID tokens; {@code sub} defaults to a random value, a {@code null} value omits the claim. */
	public void signInAs(Map<String, Object> claims) {
		this.nextClaims = claims;
	}

	/** The authorization endpoint answers with this OAuth2 error instead of a code (e.g. {@code access_denied}). */
	public void failAuthorization(String error) {
		this.authorizeError = error;
	}

	/** The token endpoint answers {@code 400} with this error. */
	public void failTokenRequest(String error, String description) {
		this.tokenError = error;
		this.tokenErrorDescription = description;
	}

	public Map<String, String> lastAuthorizeRequest() {
		return authorizeRequests.getLast();
	}

	/** The authorization code most recently issued. */
	public String lastCode() {
		return lastCode;
	}

	/** The ID token most recently issued. */
	public String lastIdToken() {
		return lastIdToken;
	}

	public List<Map<String, String>> tokenRequests() {
		return List.copyOf(tokenRequests);
	}

	private void discovery(HttpExchange exchange) throws IOException {
		Map<String, Object> metadata = new LinkedHashMap<>();
		metadata.put("issuer", issuer);
		metadata.put("authorization_endpoint", issuer + "/authorize");
		metadata.put("token_endpoint", issuer + "/token");
		metadata.put("jwks_uri", issuer + "/jwks");
		metadata.put("end_session_endpoint", issuer + "/logout");
		metadata.put("response_types_supported", List.of("code"));
		metadata.put("subject_types_supported", List.of("public", "pairwise"));
		metadata.put("id_token_signing_alg_values_supported", List.of("RS256"));
		metadata.put("token_endpoint_auth_methods_supported", List.of("client_secret_basic", "client_secret_post"));
		metadata.put("scopes_supported", List.of("openid", "profile", "email", "offline_access"));
		metadata.put("code_challenge_methods_supported", List.of("S256"));
		send(exchange, 200, JSONObjectUtils.toJSONString(metadata));
	}

	private void authorize(HttpExchange exchange) throws IOException {
		Map<String, String> params = parse(exchange.getRequestURI().getRawQuery());
		authorizeRequests.add(params);
		String redirect = params.get("redirect_uri");
		String state = URLEncoder.encode(params.getOrDefault("state", ""), StandardCharsets.UTF_8);
		String location;
		if (authorizeError != null) {
			location = redirect + "?error=" + authorizeError + "&error_description=AADSTS65004%3A+User+declined&state="
					+ state;
		}
		else {
			String code = UUID.randomUUID().toString();
			lastCode = code;
			codes.put(code, new Grant(redirect, params.get("code_challenge"), params.get("nonce"), nextClaims));
			location = redirect + "?code=" + code + "&state=" + state;
		}
		exchange.getResponseHeaders().add("Location", location);
		exchange.sendResponseHeaders(302, -1);
		exchange.close();
	}

	private void token(HttpExchange exchange) throws IOException {
		Map<String, String> params = parse(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
		tokenRequests.add(params);
		String expected = "Basic " + Base64.getEncoder()
			.encodeToString((CLIENT_ID + ":" + CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
		if (!expected.equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
			error(exchange, 401, "invalid_client", "AADSTS7000215: Invalid client secret provided.");
			return;
		}
		if (tokenError != null) {
			error(exchange, 400, tokenError, tokenErrorDescription);
			return;
		}
		Grant grant = codes.remove(params.getOrDefault("code", ""));
		if (grant == null || !"authorization_code".equals(params.get("grant_type"))
				|| !grant.redirectUri().equals(params.get("redirect_uri"))
				|| params.get("code_verifier") == null
				|| !s256(params.get("code_verifier")).equals(grant.codeChallenge())) {
			error(exchange, 400, "invalid_grant", "AADSTS70000: The code is invalid.");
			return;
		}
		TestJwt.Builder idToken = TestJwt.builder().issuer(issuer).audience(CLIENT_ID);
		idToken.subject("pairwise-" + UUID.randomUUID());
		grant.claims().forEach((name, value) -> {
			if ("sub".equals(name)) {
				idToken.subject((String) value);
			}
			else if (value != null) {
				idToken.claim(name, value);
			}
		});
		if (grant.nonce() != null) {
			idToken.claim("nonce", grant.nonce());
		}
		Map<String, Object> response = new LinkedHashMap<>();
		response.put("access_token", ACCESS_TOKEN_PREFIX + UUID.randomUUID());
		response.put("token_type", "Bearer");
		response.put("expires_in", 3600);
		response.put("refresh_token", REFRESH_TOKEN_PREFIX + UUID.randomUUID());
		response.put("scope", "openid profile");
		lastIdToken = idToken.sign();
		response.put("id_token", lastIdToken);
		send(exchange, 200, JSONObjectUtils.toJSONString(response));
	}

	private static void error(HttpExchange exchange, int status, String error, String description) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("error", error);
		if (description != null) {
			body.put("error_description", description);
		}
		send(exchange, status, JSONObjectUtils.toJSONString(body));
	}

	private static void send(HttpExchange exchange, int status, String json) throws IOException {
		byte[] body = json.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(status, body.length);
		exchange.getResponseBody().write(body);
		exchange.close();
	}

	private static Map<String, String> parse(String query) {
		Map<String, String> params = new LinkedHashMap<>();
		if (query == null || query.isEmpty()) {
			return params;
		}
		for (String pair : query.split("&")) {
			int eq = pair.indexOf('=');
			String name = URLDecoder.decode((eq < 0) ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
			String value = (eq < 0) ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
			params.put(name, value);
		}
		return params;
	}

	private static String s256(String verifier) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
			return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** Query parameters of a URI such as a {@code Location} header. */
	public static Map<String, String> query(URI uri) {
		return parse(uri.getRawQuery());
	}

	private record Grant(String redirectUri, String codeChallenge, String nonce, Map<String, Object> claims) {
	}

}
