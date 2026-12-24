package dev.myatlas.shared.security;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.util.StringUtils;

/**
 * The signed-in user from the validated ID token alone: no user-info call, because the ID token carries every claim
 * Atlas needs ({@code iss}, the subject claim, {@code name}). A token without the subject claim fails the sign-in
 * ({@value #MISSING_SUBJECT_CLAIM}) instead of creating a session that every API call would reject.
 */
final class IdTokenUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

	static final String MISSING_SUBJECT_CLAIM = "missing_subject_claim";

	private final OidcUserService delegate = new OidcUserService();

	private final String subjectClaim;

	IdTokenUserService(String subjectClaim) {
		this.subjectClaim = subjectClaim;
		this.delegate.setRetrieveUserInfo(request -> false);
	}

	@Override
	public OidcUser loadUser(OidcUserRequest request) {
		Object subject = request.getIdToken().getClaims().get(subjectClaim);
		if (subject == null || !StringUtils.hasText(subject.toString())) {
			throw new OAuth2AuthenticationException(new OAuth2Error(MISSING_SUBJECT_CLAIM,
					"The ID token has no " + subjectClaim + " claim", null));
		}
		return delegate.loadUser(request);
	}

}
