package dev.myatlas.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.myatlas.AbstractConstraintsIT;

/** Framework tables of the browser session store (V120, bff-session.md §2.4). */
class SessionStoreConstraintsIT extends AbstractConstraintsIT {

	private static final String SESSION = """
			insert into atlas.spring_session (primary_id, session_id, creation_time, last_access_time,
			  max_inactive_interval, expiry_time) values (?, ?, 0, 0, 1800, 1800000)""";

	private static final String ATTRIBUTE = """
			insert into atlas.spring_session_attributes (session_primary_id, attribute_name, attribute_bytes)
			values (?, 'returnTo', '"/"'::jsonb)""";

	@Test
	void sessionIdsAreUnique() {
		String sessionId = UUID.randomUUID().toString();
		jdbc.update(SESSION, UUID.randomUUID().toString(), sessionId);
		assertViolates("ux_spring_session_session_id", SESSION, UUID.randomUUID().toString(), sessionId);
	}

	@Test
	void attributesBelongToASessionAndGoWithIt() {
		assertViolates("fk_spring_session_attributes_session", ATTRIBUTE, UUID.randomUUID().toString());
		String primaryId = UUID.randomUUID().toString();
		jdbc.update(SESSION, primaryId, UUID.randomUUID().toString());
		jdbc.update(ATTRIBUTE, primaryId);
		jdbc.update("delete from atlas.spring_session where primary_id = ?", primaryId);
		assertThat(count(
				"select count(*) from atlas.spring_session_attributes where session_primary_id = ?", primaryId))
			.isZero();
	}

}
