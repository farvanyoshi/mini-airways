package org.cis1200.airways;

/**
 * Departure
 */
public record Departure(Leg travelLeg, Airport destination, int direction) {

}