package org.cis1200.airways;

import java.awt.geom.Point2D;

interface RouteLeg extends Drawable {
    double getLength();

    Point2D getPosition(double distance);
}
