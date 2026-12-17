package com.example.navicampus;

import android.location.Location;
import com.google.android.gms.maps.model.LatLng;
import java.util.List;

//Distance and route position maths used by the route line
public class route_geometry {

    private static final double METERS_PER_DEGREE = 111320.0;

    //The closest point on a route to the user
    public static class nearest_result {
        public final int segment_index;
        public final LatLng snapped_point;
        public final float distance_meters;

        public nearest_result(int segment_index, LatLng snapped_point, float distance_meters) {
            this.segment_index = segment_index;
            this.snapped_point = snapped_point;
            this.distance_meters = distance_meters;
        }
    }

    //Straight-line distance between two points
    public static float distance_meters(LatLng from_point, LatLng to_point) {
        float[] result = new float[1];
        Location.distanceBetween(
                from_point.latitude, from_point.longitude,
                to_point.latitude, to_point.longitude,
                result
        );
        return result[0];
    }

    //Finds the closest point on the route to the user and which stretch of line it is on
    public static nearest_result find_nearest_segment(List<LatLng> route_points, LatLng user_point) {
        if (route_points.size() < 2) {
            LatLng only_point = route_points.get(0);
            return new nearest_result(0, only_point, distance_meters(user_point, only_point));
        }

        double longitude_scale = Math.cos(Math.toRadians(user_point.latitude)) * METERS_PER_DEGREE;

        double best_distance = Double.MAX_VALUE;
        int best_index = 0;
        LatLng best_point = route_points.get(0);

        //Checks every stretch of the route and keeps the closest one
        for (int index = 0; index < route_points.size() - 1; index++) {
            LatLng start_point = route_points.get(index);
            LatLng end_point = route_points.get(index + 1);

            double start_x = (start_point.longitude - user_point.longitude) * longitude_scale;
            double start_y = (start_point.latitude - user_point.latitude) * METERS_PER_DEGREE;
            double end_x = (end_point.longitude - user_point.longitude) * longitude_scale;
            double end_y = (end_point.latitude - user_point.latitude) * METERS_PER_DEGREE;

            double delta_x = end_x - start_x;
            double delta_y = end_y - start_y;
            double length_squared = delta_x * delta_x + delta_y * delta_y;

            double fraction = 0;
            if (length_squared > 0) {
                fraction = -(start_x * delta_x + start_y * delta_y) / length_squared;
                fraction = Math.max(0, Math.min(1, fraction));
            }

            double closest_x = start_x + fraction * delta_x;
            double closest_y = start_y + fraction * delta_y;
            double distance = Math.sqrt(closest_x * closest_x + closest_y * closest_y);

            if (distance < best_distance) {
                best_distance = distance;
                best_index = index;
                best_point = new LatLng(
                        start_point.latitude + fraction * (end_point.latitude - start_point.latitude),
                        start_point.longitude + fraction * (end_point.longitude - start_point.longitude)
                );
            }
        }

        return new nearest_result(best_index, best_point, (float) best_distance);
    }
}
