package dev.myatlas.shared.security;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;

/**
 * Captures the {@link SecurityEvents} log (or, with {@link #everything()}, every log event) while a test runs;
 * {@link #close()} detaches it.
 */
final class SecurityEventLog implements AutoCloseable {

	private final Logger logger;

	private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

	SecurityEventLog() {
		this((Logger) LoggerFactory.getLogger(SecurityEvents.class));
	}

	private SecurityEventLog(Logger logger) {
		this.logger = logger;
		appender.start();
		logger.addAppender(appender);
	}

	static SecurityEventLog everything() {
		return new SecurityEventLog((Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME));
	}

	/** Everything logged so far, including key-value pairs and exception messages. */
	String text() {
		StringBuilder text = new StringBuilder();
		for (ILoggingEvent event : appender.list) {
			text.append(event.getFormattedMessage()).append(' ').append(event.getKeyValuePairs()).append('\n');
			for (var thrown = event.getThrowableProxy(); thrown != null; thrown = thrown.getCause()) {
				text.append(thrown.getClassName()).append(": ").append(thrown.getMessage()).append('\n');
			}
		}
		return text.toString();
	}

	/** Messages and key-value pairs of the events logged so far, as {@code message -> fields}. */
	List<Map<String, Object>> events() {
		return appender.list.stream().map(event -> {
			Map<String, Object> fields = new LinkedHashMap<>();
			fields.put("message", event.getFormattedMessage());
			fields.put("level", event.getLevel().toString());
			if (event.getKeyValuePairs() != null) {
				for (KeyValuePair pair : event.getKeyValuePairs()) {
					fields.put(pair.key, pair.value);
				}
			}
			return fields;
		}).toList();
	}

	Map<String, Object> last(String action) {
		return events().stream()
			.filter(event -> action.equals(event.get("event.action")))
			.reduce((first, second) -> second)
			.orElseThrow(() -> new AssertionError("No " + action + " event in " + events()));
	}

	@Override
	public void close() {
		logger.detachAppender(appender);
	}

}
