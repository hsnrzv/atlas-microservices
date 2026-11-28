package dev.myatlas.shared.scheduling;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables {@code @Scheduled} housekeeping tasks. Every task must be idempotent and safe to run on several replicas
 * at the same time (PLAN-DATABASE §11).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class SchedulingConfiguration {

}
