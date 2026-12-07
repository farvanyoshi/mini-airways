package org.cis1200.airways;

import java.util.List;

/**
 * MapDefinition
 */
public record MapDefinition(String name, List<AirportSpec> airports) {

}
