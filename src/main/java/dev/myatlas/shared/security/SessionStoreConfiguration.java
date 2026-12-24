package dev.myatlas.shared.security;

import org.springframework.beans.factory.BeanClassLoaderAware;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.convert.support.GenericConversionService;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;

/**
 * Browser sessions in PostgreSQL (Spring Session JDBC, bff-session.md §2.4): Flyway owns the tables (V120,
 * {@code spring.session.jdbc.initialize-schema: never}); attributes are stored as {@code jsonb}.
 */
@Configuration(proxyBeanMethods = false)
class SessionStoreConfiguration implements BeanClassLoaderAware {

	/** Spring Session sends bytes; PostgreSQL turns the UTF-8 JSON into {@code jsonb}. */
	static final String CREATE_ATTRIBUTE_QUERY = """
			INSERT INTO %TABLE_NAME%_ATTRIBUTES (SESSION_PRIMARY_ID, ATTRIBUTE_NAME, ATTRIBUTE_BYTES)
			VALUES (?, ?, convert_from(?, 'UTF8')::jsonb)
			""";

	static final String UPDATE_ATTRIBUTE_QUERY = """
			UPDATE %TABLE_NAME%_ATTRIBUTES
			SET ATTRIBUTE_BYTES = convert_from(?, 'UTF8')::jsonb
			WHERE SESSION_PRIMARY_ID = ?
			AND ATTRIBUTE_NAME = ?
			""";

	private ClassLoader classLoader = SessionStoreConfiguration.class.getClassLoader();

	@Override
	public void setBeanClassLoader(ClassLoader classLoader) {
		this.classLoader = classLoader;
	}

	@Bean
	ConversionService springSessionConversionService() {
		JsonSessionAttributes json = new JsonSessionAttributes(classLoader);
		GenericConversionService conversion = new GenericConversionService();
		conversion.addConverter(Object.class, byte[].class, json::write);
		conversion.addConverter(byte[].class, Object.class, json::read);
		return conversion;
	}

	/** Runs after Boot's customizer, whose {@code setTableName} resets the queries. */
	@Bean
	@Order(Ordered.LOWEST_PRECEDENCE)
	SessionRepositoryCustomizer<JdbcIndexedSessionRepository> jsonbSessionAttributes() {
		return repository -> {
			repository.setCreateSessionAttributeQuery(CREATE_ATTRIBUTE_QUERY);
			repository.setUpdateSessionAttributeQuery(UPDATE_ATTRIBUTE_QUERY);
		};
	}

}
