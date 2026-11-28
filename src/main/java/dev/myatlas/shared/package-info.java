/**
 * Foundation types every module may use: owner identity, money, planned dates, measurements, the error model and
 * the HTTP conventions of API-CONTRACT §3–§8. An OPEN module, so its sub-packages are visible to all modules; it
 * depends on no business module.
 */
@ApplicationModule(type = ApplicationModule.Type.OPEN, displayName = "Shared")
package dev.myatlas.shared;

import org.springframework.modulith.ApplicationModule;
