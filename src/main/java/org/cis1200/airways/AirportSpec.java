package org.cis1200.airways;

public record AirportSpec(double normX, double normY, int opensAtSeconds) {
    public AirportSpec {
        normX = Math.max(0.0, Math.min(1.0, normX));
        normY = Math.max(0.0, Math.min(1.0, normY));
    }
}
