package com.example.vehicle_routing_problem.route;

import java.util.ArrayList;
import java.util.List;

/**
 * Straßenverlauf einer Teilstrecke mit Zeitstempeln.
 *
 * <p>Ein Fahrabschnitt dauert länger als die Summe seiner Straßensegmente, weil er die Abbiegezeit enthält.
 * Sein Endpunkt kommt deshalb zweimal vor: bei der Ankunft an der Kreuzung und bei der Weiterfahrt.
 *
 * @param times Sekunden seit Beginn der Teilstrecke, ein Wert pro Koordinate, nie fallend
 */
record LegPath(List<double[]> coordinates, List<Double> times) {

	static LegPath of(OsrmClient.Leg leg) {
		List<double[]> coordinates = new ArrayList<>();
		List<Double> times = new ArrayList<>();
		double[] segmentDurations = leg.annotation().duration();
		double stepStart = 0;
		int segment = 0;
		for (OsrmClient.Step step : leg.steps()) {
			double stepEnd = stepStart + step.duration();
			double time = stepStart;
			List<double[]> points = step.geometry().coordinates();
			for (int i = 0; i < points.size(); i++) {
				if (i > 0 && segment < segmentDurations.length) {
					// OSRM rundet auf Zehntel, die Summe kann den Abschnitt daher minimal überschreiten.
					time = Math.min(time + segmentDurations[segment++], stepEnd);
				}
				coordinates.add(points.get(i));
				times.add(time);
			}
			stepStart = stepEnd;
		}
		return new LegPath(coordinates, times);
	}

}
