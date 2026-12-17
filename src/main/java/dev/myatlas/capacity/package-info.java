/**
 * Capacity: the owner's weekly availability, personal time commitments and planned weekly time per goal or node,
 * compared week by week with explainable conflicts; nothing is rescheduled automatically (API-CONTRACT §9.9). Goals
 * and nodes are referenced logically and validated through {@link dev.myatlas.goals.GoalQueries}; plans of deleted
 * goals and nodes are removed by listeners. The base package is the published API.
 */
@ApplicationModule(displayName = "Capacity", allowedDependencies = { "shared", "goals" })
package dev.myatlas.capacity;

import org.springframework.modulith.ApplicationModule;
