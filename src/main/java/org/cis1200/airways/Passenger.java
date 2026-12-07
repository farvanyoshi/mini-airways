package org.cis1200.airways;

import java.util.ArrayList;
import java.util.List;

/**
 * Passenger
 */
class Passenger {
    private final Airport destination;
    private List<Airport> itinerary = List.of();
    private int nextStopIndex = 0;

    public Passenger(Airport destination) {
        this.destination = destination;
    }

    public Airport getDestination() {
        return destination;
    }

    public Airport nextStop() {
        return nextStopIndex < itinerary.size() ? itinerary.get(nextStopIndex) : null;
    }

    public void setItinerary(List<Airport> stops) {
        nextStopIndex = 0;
        itinerary = new ArrayList<>(stops);
    }

    public void recordArrival(Airport airport) {
        if (airport == nextStop()) {
            nextStopIndex++;
        }
    }

    public List<Airport> remainingStops() {
        return List.copyOf(itinerary.subList(nextStopIndex, itinerary.size()));
    }
}
