package com.example.vehicle_routing_problem.route;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LegPathTests {

	@Test
	void waitsAtTheJunctionForTheTurnDuration() {
		OsrmClient.Leg leg = new OsrmClient.Leg(300, 20, List.of(
				step(12, new double[] { 0, 0 }, new double[] { 1, 0 }, new double[] { 2, 0 }),
				step(8, new double[] { 2, 0 }, new double[] { 2, 1 }),
				step(0, new double[] { 2, 1 }, new double[] { 2, 1 })),
				new OsrmClient.Annotation(new double[] { 4, 5, 8.1 }, new double[] { 4, 5, 8.1 }));

		LegPath path = LegPath.of(leg);

		assertThat(path.times()).containsExactly(0.0, 4.0, 9.0, 12.0, 20.0, 20.0, 20.0);
		assertThat(path.coordinates()).hasSameSizeAs(path.times());
		assertThat(path.coordinates().get(3)).containsExactly(2, 0);
	}

	private static OsrmClient.Step step(double duration, double[]... coordinates) {
		return new OsrmClient.Step(100, duration, duration, "", null, null,
				new OsrmClient.Geometry("LineString", List.of(coordinates)));
	}

}
