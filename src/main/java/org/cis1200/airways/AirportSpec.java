package org.cis1200.airways;

public record AirportSpec(String id, double normX, double normY, int opensAtSeconds) {
    public AirportSpec {
        normX = Math.clamp(normX, 0.0, 1.0);
        normY = Math.clamp(normY, 0.0, 1.0);
    }
}
