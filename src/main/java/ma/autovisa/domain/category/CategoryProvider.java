package ma.autovisa.domain.category;

import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;

/**
 * Extension point for a new approval. Adding a category means writing a subclass of Vehicle
 * and its provider, then declaring the provider in META-INF/services.
 */
public interface CategoryProvider {
    String code();
    String label();
    Vehicle create(VehicleData data);
}
