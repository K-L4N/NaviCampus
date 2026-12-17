package com.example.navicampus;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

//Listens to the phone's location and passes each reading to a callback
public class location_tracker {

    //How the activity receives new readings
    public interface location_callback {
        void on_location_changed(Location location);
    }

    private final Context context;
    private final LocationManager location_manager;
    private final location_callback callback;

    //Forwards each new reading to the callback
    private final LocationListener location_listener = new LocationListener() {
        @Override
        public void onLocationChanged(@NonNull Location location) {
            callback.on_location_changed(location);
        }

        @Override
        public void onProviderEnabled(@NonNull String provider) { }

        @Override
        public void onProviderDisabled(@NonNull String provider) { }

        @Override
        public void onStatusChanged(String provider, int status, Bundle extras) { }
    };

    //Gets Android's location service ready
    public location_tracker(Context context, location_callback callback) {
        this.context = context.getApplicationContext();
        this.location_manager = (LocationManager) this.context.getSystemService(Context.LOCATION_SERVICE);
        this.callback = callback;
    }

    //Whether the user has allowed precise location
    public boolean has_permission() {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    //Starts listening, returns false if it couldn't
    @SuppressLint("MissingPermission")
    public boolean start(long interval_ms, float min_distance_meters) {
        stop();

        if (!has_permission()) {
            return false;
        }

        boolean started = false;
        try {
            if (location_manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                location_manager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, interval_ms, min_distance_meters, location_listener);
                started = true;
            }
            if (location_manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                location_manager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, interval_ms, min_distance_meters, location_listener);
                started = true;
            }
        } catch (SecurityException | IllegalArgumentException start_error) {
            return false;
        }

        return started;
    }

    //Stops listening
    public void stop() {
        location_manager.removeUpdates(location_listener);
    }
}
