package ma.autovisa.domain;

import java.time.LocalDate;

/** Inventory record of a device. It lives independently of the inspections where it was used. */
public record Device(int id, String serialNumber, String description, String driverCode, LocalDate calibratedUntil) {

    public boolean calibrationValid(LocalDate day) { return !day.isAfter(calibratedUntil); }

    @Override public boolean equals(Object o) { return o instanceof Device other && other.id == id; }
    @Override public int hashCode() { return Integer.hashCode(id); }
    @Override public String toString() { return description; }
}
