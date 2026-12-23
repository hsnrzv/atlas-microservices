package dev.myatlas.property.domain;

/**
 * {@code ONE_TIME}: an acquisition cost (transfer tax, notary, agent, renovation); {@code MONTHLY} or {@code YEARLY}: a
 * running cost (non-recoverable service charges, maintenance reserve, insurance, property tax).
 */
public enum CostItemKind {

	ONE_TIME, MONTHLY, YEARLY

}
