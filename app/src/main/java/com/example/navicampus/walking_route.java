package com.example.navicampus;

import com.google.android.gms.maps.model.LatLng;
import java.util.List;

public class walking_route { //Creates a class for the walking routes

    //Variable for the walking routes
    private final List<LatLng> points;
    private final int distance_meters;
    private final int duration_seconds;

    public walking_route( //Establishes the attributes of a walking route object
            List<LatLng> points,
            int distance_meters,
            int duration_seconds
    ) {
        this.points = points;
        this.distance_meters = distance_meters;
        this.duration_seconds = duration_seconds;
    }

    //Stores the data received from other java files into the object
    public List<LatLng> get_points() { return points; }

    public int get_distance_meters() { return distance_meters; }

    public int get_duration_seconds() { return duration_seconds; }
}
