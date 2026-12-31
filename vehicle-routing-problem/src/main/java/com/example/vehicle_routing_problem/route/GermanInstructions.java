package com.example.vehicle_routing_problem.route;

/** Übersetzt OSRM-Manöver in Fahranweisungen; OSRM selbst liefert nur strukturierte Daten. */
final class GermanInstructions {

	private GermanInstructions() {
	}

	static String describe(OsrmClient.Step step) {
		OsrmClient.Maneuver maneuver = step.maneuver();
		String road = road(step);
		String onto = road.isEmpty() ? "" : " auf " + road;
		String modifier = maneuver.modifier() == null ? "straight" : maneuver.modifier();

		return switch (maneuver.type()) {
			case "depart" -> road.isEmpty() ? "Losfahren" : "Losfahren auf " + road;
			case "arrive" -> switch (modifier) {
				case "left", "slight left", "sharp left" -> "Ziel erreicht (links)";
				case "right", "slight right", "sharp right" -> "Ziel erreicht (rechts)";
				default -> "Ziel erreicht";
			};
			case "roundabout", "rotary" -> maneuver.exit() == null
					? "In den Kreisverkehr fahren"
					: "Im Kreisverkehr die " + maneuver.exit() + ". Ausfahrt nehmen" + onto;
			case "exit roundabout", "exit rotary" -> "Kreisverkehr verlassen" + onto;
			case "merge" -> "Einfädeln" + onto;
			case "on ramp" -> "Auffahrt nehmen" + onto;
			case "off ramp" -> "Ausfahrt nehmen" + onto;
			case "fork" -> modifier.contains("left") ? "Links halten" + onto
					: modifier.contains("right") ? "Rechts halten" + onto
					: "Geradeaus halten" + onto;
			default -> turn(modifier) + onto;
		};
	}

	private static String turn(String modifier) {
		return switch (modifier) {
			case "left" -> "Links abbiegen";
			case "slight left" -> "Leicht links abbiegen";
			case "sharp left" -> "Scharf links abbiegen";
			case "right" -> "Rechts abbiegen";
			case "slight right" -> "Leicht rechts abbiegen";
			case "sharp right" -> "Scharf rechts abbiegen";
			case "uturn" -> "Wenden";
			default -> "Geradeaus weiterfahren";
		};
	}

	private static String road(OsrmClient.Step step) {
		String name = step.name() == null ? "" : step.name();
		String ref = step.ref() == null ? "" : step.ref();
		if (name.isEmpty() || ref.isEmpty()) {
			return name + ref;
		}
		return name + " (" + ref + ")";
	}

}
