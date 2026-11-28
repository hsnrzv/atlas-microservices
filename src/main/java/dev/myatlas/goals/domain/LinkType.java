package dev.myatlas.goals.domain;

/** Type of a link between two goals of the same owner (API-CONTRACT §9.5). */
public enum LinkType {

	SUPPORTS, DEPENDS_ON, CONFLICTS_WITH, AFFECTS, RELATED_TO

}
