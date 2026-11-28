/**
 * Ikigai / Life Dimensions: the owner's settings of the seven canonical areas (label, colour token, order,
 * hidden, focused), created lazily (API-CONTRACT §9.4, FQ-17). The base package is the published API:
 * {@link dev.myatlas.ikigai.IkigaiAreaKey} and {@link dev.myatlas.ikigai.LifeDimensions}.
 */
@ApplicationModule(displayName = "Ikigai", allowedDependencies = "shared")
package dev.myatlas.ikigai;

import org.springframework.modulith.ApplicationModule;
