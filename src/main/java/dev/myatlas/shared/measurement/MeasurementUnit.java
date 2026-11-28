package dev.myatlas.shared.measurement;

/** Units of a {@link Measurement}; a raw number is never interpreted without one (API-CONTRACT §5). */
public enum MeasurementUnit {

	KG(Dimension.MASS), LB(Dimension.MASS), CM(Dimension.LENGTH), IN(Dimension.LENGTH);

	private final Dimension dimension;

	MeasurementUnit(Dimension dimension) {
		this.dimension = dimension;
	}

	public Dimension dimension() {
		return dimension;
	}

	public enum Dimension {
		MASS, LENGTH
	}

}
