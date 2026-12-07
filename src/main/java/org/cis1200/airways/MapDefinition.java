package org.cis1200.airways;

import java.util.Comparator;
import java.util.List;

/**
 * MapDefinition
 */
public record MapDefinition(String name, List<AirportSpec> airports) {
    public MapDefinition {
        // guarantees airports is sorted for GamePanel
        airports = airports.stream()
                    .sorted(Comparator.comparingInt(AirportSpec::opensAtSeconds))
                    .toList();
    }
}
