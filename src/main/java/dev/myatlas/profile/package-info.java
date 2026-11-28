/**
 * Profile: the owner ({@code profile_app_user}, created just in time per token issuer and subject), preferences,
 * optional personal context and append-only baseline snapshots (PLAN-DATABASE §6.2, D-7). The base package is the
 * published API: {@link dev.myatlas.profile.ProfileOnboarding} for the onboarding wizard and the value types it
 * takes, {@link dev.myatlas.profile.ProfileQueries} for read models and the events {@link dev.myatlas.profile.OwnerRegistered} and {@link dev.myatlas.profile.PreferencesChanged}.
 */
@ApplicationModule(displayName = "Profile", allowedDependencies = "shared")
package dev.myatlas.profile;

import org.springframework.modulith.ApplicationModule;
