package com.example.vehicle_routing_problem.route;

import java.util.ArrayList;
import java.util.List;

/**
 * Abbiegekosten eines Manövers in Sekunden, gemessen am Routing-Graphen statt aus dem Profil nachgerechnet.
 *
 * <p>OSRM nennt Abbiegekosten nicht einzeln. Sie sind die Differenz zwischen einem Fahrabschnitt (mit
 * Abbiegekosten) und der Summe seiner Straßensegmente (ohne). {@code delivery.lua} erhöht nur das Gewicht,
 * nicht die Fahrzeit; was das Gewicht über die Fahrzeit hinaus kostet, ist also der künstliche Zuschlag.
 *
 * <p>Ein Abschnitt enthält auch Kreuzungen ohne eigene Ansage. Ihr Anteil lässt sich nur dort abtrennen, wo
 * das Manöver selbst keinen Zuschlag haben kann, also bei allem außer Linksabbiegen und Wenden.
 *
 * @param direction left, right, uturn oder null, wenn das Manöver keine Kurve ist
 * @param duration realistische Zeit fürs Abbiegen, inklusive Ampeln und Kreuzungen auf dem Weg dorthin
 * @param penalty künstlicher Zuschlag dieses Manövers
 * @param unannouncedPenalty künstlicher Zuschlag für Kreuzungen ohne Ansage auf dem Weg dorthin
 * @param restrictedAccess auf dem Weg dorthin beginnt eine Anliegerstraße, die OSRM mit einem Sperrgewicht belegt
 */
record TurnCost(String direction, double duration, double penalty, double unannouncedPenalty,
		boolean restrictedAccess) {

	/** {@code constants.max_turn_weight} in OSRM. */
	private static final double MAX_TURN_WEIGHT = 3276.7;

	/** Ein Eintrag pro Fahrabschnitt der Teilstrecke, in gleicher Reihenfolge. */
	static List<TurnCost> of(OsrmClient.Leg leg) {
		List<TurnCost> costs = new ArrayList<>();
		// Die Kosten eines Manövers stecken im Abschnitt davor, die Losfahrt hat deshalb keine.
		double duration = 0;
		double weight = 0;
		int segment = 0;
		for (OsrmClient.Step step : leg.steps()) {
			costs.add(of(direction(step.maneuver()), duration, weight));

			duration = step.duration();
			weight = step.weight();
			int end = Math.min(segment + step.geometry().coordinates().size() - 1, leg.annotation().weight().length);
			for (; segment < end; segment++) {
				duration -= leg.annotation().duration()[segment];
				weight -= leg.annotation().weight()[segment];
			}
		}
		return costs;
	}

	private static TurnCost of(String direction, double duration, double weight) {
		double restrictions = Math.floor((weight + 1) / MAX_TURN_WEIGHT);
		double penalty = tenths(weight - restrictions * MAX_TURN_WEIGHT - duration);
		boolean ownPenalty = "left".equals(direction) || "uturn".equals(direction);
		return new TurnCost(direction, tenths(duration), ownPenalty ? penalty : 0, ownPenalty ? 0 : penalty,
				restrictions > 0);
	}

	private static String direction(OsrmClient.Maneuver maneuver) {
		String modifier = maneuver.modifier();
		return switch (maneuver.type()) {
			case "depart", "arrive", "roundabout", "rotary", "exit roundabout", "exit rotary" -> null;
			default -> modifier == null ? null
					: modifier.endsWith("left") ? "left"
					: modifier.endsWith("right") ? "right"
					: modifier.equals("uturn") ? "uturn"
					: null;
		};
	}

	/** OSRM rundet auf Zehntel; winzige negative Reste sind Rundungsfehler. */
	private static double tenths(double seconds) {
		return Math.max(0, Math.round(seconds * 10) / 10.0);
	}

}
