package dev.myatlas.tradinglearning.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/** The area of trading a topic belongs to. */
@Schema(name = "TradingTopicArea", enumAsRef = true)
public enum TradingTopicArea {

	TECHNICAL_ANALYSIS, FUNDAMENTAL_ANALYSIS, MACRO, RISK_MANAGEMENT, PSYCHOLOGY, ROUTINE_AND_REVIEW, OTHER

}
