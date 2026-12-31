package com.example.vehicle_routing_problem.address;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
class AddressController {

	private static final int MAX_ADDRESSES = 100;

	/** {@code confidence} ist die Trefferqualität von Mapbox: exact, high, medium, low oder null. */
	record Address(int id, String name, String address, double lon, double lat, String confidence) {
	}

	record ImportError(int row, String address, String reason) {
	}

	record ImportResult(List<Address> addresses, List<ImportError> errors) {
	}

	private final MapboxGeocoder geocoder;

	AddressController(MapboxGeocoder geocoder) {
		this.geocoder = geocoder;
	}

	@PostMapping("/api/addresses/import")
	ImportResult importCsv(@RequestParam MultipartFile file) throws IOException {
		List<AddressRow> rows;
		try {
			rows = AddressCsvParser.parse(file.getBytes());
		}
		catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
		}
		if (rows.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Die Datei enthält keine Adressen.");
		}
		if (rows.size() > MAX_ADDRESSES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Höchstens " + MAX_ADDRESSES + " Adressen pro Datei.");
		}

		List<ImportError> errors = new ArrayList<>();
		List<AddressRow> usable = new ArrayList<>();
		for (AddressRow row : rows) {
			if (row.address().isBlank()) {
				errors.add(new ImportError(row.row(), "", "Adresse fehlt"));
			}
			else {
				usable.add(row);
			}
		}

		List<Address> addresses = new ArrayList<>();
		if (!usable.isEmpty()) {
			List<Optional<MapboxGeocoder.Match>> matches =
					geocoder.geocode(usable.stream().map(AddressRow::address).toList());
			for (int i = 0; i < usable.size(); i++) {
				AddressRow row = usable.get(i);
				matches.get(i).ifPresentOrElse(
						match -> addresses.add(new Address(row.row(), row.name(), match.address(),
								match.lon(), match.lat(), match.confidence())),
						() -> errors.add(new ImportError(row.row(), row.address(), "Nicht gefunden")));
			}
		}
		errors.sort(Comparator.comparingInt(ImportError::row));
		return new ImportResult(addresses, errors);
	}

}
