/**
 * Onboarding: the setup wizard's state per owner and step (API-CONTRACT §9.3). Step payloads are applied by the
 * owning modules through their published APIs ({@code profile}, {@code ikigai}); this module stores no step data.
 */
@ApplicationModule(displayName = "Onboarding", allowedDependencies = { "shared", "profile", "ikigai" })
package dev.myatlas.onboarding;

import org.springframework.modulith.ApplicationModule;
