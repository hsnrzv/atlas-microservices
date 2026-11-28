package dev.myatlas.profile;

import dev.myatlas.shared.OwnerId;

/** Published when an owner is created just in time on the first authenticated request. */
public record OwnerRegistered(OwnerId owner) {
}
