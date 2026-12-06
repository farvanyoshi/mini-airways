package org.cis1200.airways;

import java.util.List;

/**
 * Passenger
 */
class Passenger {
    private Airport destination;
    private List<Airport> itinerary;
    private int nextStopIndex = 0;

    public Passenger(Airport destination) {
        this.destination = destination;
        
        // TODO: implement proper BFS-based itinerary
        this.itinerary = List.of(destination);
    }

    public Airport getDestination() {
        return destination;
    }

    public Airport nextStop() {
        return nextStopIndex < itinerary.size() ? itinerary.get(nextStopIndex) : null;
    }
}
