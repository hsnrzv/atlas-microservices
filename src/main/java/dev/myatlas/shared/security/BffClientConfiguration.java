package dev.myatlas.shared.security;

import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.oauth2.client.autoconfigure.ConditionalOnOAuth2ClientRegistrationProperties;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientProperties;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientPropertiesMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.core.Authentication;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The web BFF's OIDC client (bff-session.md §2.3, §2.8), active once the environment sets
 * {@code spring.security.oauth2.client.registration.oidc.client-id}. The environment supplies only the client ID,
 * the secret and the provider's issuer; the callback path, the scopes and the name attribute are fixed here.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnOAuth2ClientRegistrationProperties
@EnableConfigurationProperties(OAuth2ClientProperties.class)
class BffClientConfiguration {

	static final String REGISTRATION_ID = "oidc";

	static final String REDIRECT_URI = "{baseUrl}/api/auth/login/oauth2/code/{registrationId}";

	@Bean
	ClientRegistrationRepository clientRegistrationRepository(OAuth2ClientProperties properties,
			AtlasSecurityProperties atlasSecurity) {
		List<ClientRegistration> registrations = new OAuth2ClientPropertiesMapper(properties).asClientRegistrations()
			.values()
			.stream()
			.map(registration -> ClientRegistration.withClientRegistration(registration)
				.redirectUri(REDIRECT_URI)
				.scope("openid", "profile")
				.userNameAttributeName(atlasSecurity.subjectClaim())
				.build())
			.toList();
		return new InMemoryClientRegistrationRepository(registrations);
	}

	/**
	 * Keeps no access or refresh token (BFF-2): the backend calls no API on the user's behalf, and the ID token in the
	 * session is enough for logout.
	 */
	@Bean
	OAuth2AuthorizedClientRepository authorizedClientRepository() {
		return new OAuth2AuthorizedClientRepository() {

			@Override
			public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String clientRegistrationId,
					Authentication principal, HttpServletRequest request) {
				return null;
			}

			@Override
			public void saveAuthorizedClient(OAuth2AuthorizedClient authorizedClient, Authentication principal,
					HttpServletRequest request, HttpServletResponse response) {
			}

			@Override
			public void removeAuthorizedClient(String clientRegistrationId, Authentication principal,
					HttpServletRequest request, HttpServletResponse response) {
			}

		};
	}

}
