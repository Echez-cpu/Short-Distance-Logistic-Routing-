package com.example.vehicle_routing_problem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VehicleRoutingProblemApplication {

	public static void main(String[] args) {
		SpringApplication.run(VehicleRoutingProblemApplication.class, args);
	}

}
