package dev.myatlas;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * Signs test access tokens with a key pair generated per JVM. The public key is written to a PEM file that
 * {@link TestcontainersConfiguration} registers as {@code spring.security.oauth2.resourceserver.jwt.public-key-location},
 * so integration tests exercise the real signature, issuer, audience and expiry validation (ADR-0005).
 */
public final class TestJwt {

	public static final String ISSUER = "https://issuer.test.atlas";

	public static final String AUDIENCE = "atlas-api";

	static final String KEY_ID = "atlas-test";

	private static final KeyPair KEYS = generate();

	private static final KeyPair OTHER_KEYS = generate();

	private static Path publicKeyFile;

	private TestJwt() {
	}

	/** A valid token for a new random subject. */
	public static String newUser() {
		return forSubject("user-" + UUID.randomUUID());
	}

	public static String forSubject(String subject) {
		return builder().subject(subject).sign();
	}

	public static Builder builder() {
		return new Builder();
	}

	/** The public signing key as a JWK set, as an OIDC provider publishes it at {@code jwks_uri}. */
	static String jwkSetJson() {
		return new JWKSet(new RSAKey.Builder((RSAPublicKey) KEYS.getPublic()).keyID(KEY_ID)
			.keyUse(KeyUse.SIGNATURE)
			.algorithm(JWSAlgorithm.RS256)
			.build()).toString();
	}

	static synchronized Path publicKeyFile() {
		if (publicKeyFile == null) {
			try {
				Path file = Files.createTempFile("atlas-test-jwt", ".pem");
				file.toFile().deleteOnExit();
				String pem = "-----BEGIN PUBLIC KEY-----\n"
						+ Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(KEYS.getPublic().getEncoded())
						+ "\n-----END PUBLIC KEY-----\n";
				Files.writeString(file, pem);
				publicKeyFile = file;
			}
			catch (IOException ex) {
				throw new UncheckedIOException(ex);
			}
		}
		return publicKeyFile;
	}

	private static KeyPair generate() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			return generator.generateKeyPair();
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	public static final class Builder {

		private String issuer = ISSUER;

		private String audience = AUDIENCE;

		private String subject = "user-" + UUID.randomUUID();

		private Instant expiresAt = Instant.now().plusSeconds(600);

		private boolean foreignKey;

		private final Map<String, Object> extraClaims = new LinkedHashMap<>();

		public Builder issuer(String issuer) {
			this.issuer = issuer;
			return this;
		}

		public Builder audience(String audience) {
			this.audience = audience;
			return this;
		}

		public Builder subject(String subject) {
			this.subject = subject;
			return this;
		}

		public Builder expiresAt(Instant expiresAt) {
			this.expiresAt = expiresAt;
			return this;
		}

		/** An additional claim, for example {@code oid} or {@code name}. */
		public Builder claim(String name, Object value) {
			this.extraClaims.put(name, value);
			return this;
		}

		public Builder signedWithForeignKey() {
			this.foreignKey = true;
			return this;
		}

		public String sign() {
			JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().issueTime(Date.from(Instant.now().minusSeconds(5)))
				.expirationTime(Date.from(expiresAt));
			if (issuer != null) {
				claims.issuer(issuer);
			}
			if (audience != null) {
				claims.audience(audience);
			}
			if (subject != null) {
				claims.subject(subject);
			}
			this.extraClaims.forEach(claims::claim);
			SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY_ID).build(),
					claims.build());
			try {
				jwt.sign(new RSASSASigner((RSAPrivateKey) (foreignKey ? OTHER_KEYS : KEYS).getPrivate()));
			}
			catch (JOSEException ex) {
				throw new IllegalStateException(ex);
			}
			return jwt.serialize();
		}

	}

}
