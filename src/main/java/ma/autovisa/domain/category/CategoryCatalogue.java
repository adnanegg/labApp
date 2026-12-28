package ma.autovisa.domain.category;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;
import ma.autovisa.domain.Vehicle;
import ma.autovisa.domain.VehicleData;
import ma.autovisa.error.InvalidInputException;

/** Categories the centre is approved for, discovered at start-up. */
public final class CategoryCatalogue {
    private static final Map<String, CategoryProvider> BY_CODE = load();

    private CategoryCatalogue() { }

    private static Map<String, CategoryProvider> load() {
        Map<String, CategoryProvider> found = new TreeMap<>(Collections.reverseOrder());
        for (CategoryProvider provider : ServiceLoader.load(CategoryProvider.class)) found.put(provider.code(), provider);
        return found;
    }

    public static Collection<CategoryProvider> all() { return Collections.unmodifiableCollection(BY_CODE.values()); }

    public static Vehicle create(String code, VehicleData data) {
        CategoryProvider provider = BY_CODE.get(code);
        if (provider == null) throw new InvalidInputException("The centre is not approved for category “" + code + "”.");
        return provider.create(data);
    }
}
