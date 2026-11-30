package dev.myatlas.shared.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/** Enables {@code @Retryable} (and therefore {@link RetryOnConcurrentWrite}) on Spring beans. */
@Configuration(proxyBeanMethods = false)
@EnableResilientMethods
class ResilienceConfiguration {

}
