package ma.autovisa.domain;

import java.time.LocalDate;

/** Registration card data, common to all categories. */
public record VehicleData(PlateNumber plateNumber, String make, String model,
                          String colour, String owner, LocalDate validUntil) { }
