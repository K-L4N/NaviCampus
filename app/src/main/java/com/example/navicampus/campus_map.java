package com.example.navicampus;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import android.Manifest;
import android.annotation.SuppressLint;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.location.Location;
import android.os.Bundle;
import android.os.SystemClock;
import android.content.Intent;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Toast;
import android.widget.AutoCompleteTextView;
import android.widget.Switch;
import android.widget.Button;
import androidx.annotation.NonNull;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.MapStyleOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.gms.maps.UiSettings;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

// Campus map page: outdoor Google Map, live GPS location and indoor floor plan minimaps
public class campus_map extends AppCompatActivity implements OnMapReadyCallback {

    // Views from campus_map.xml
    private ImageButton logout_button, home_button, timetable_button;
    private Switch gps_switch, timetable_switch, indoor_switch;
    private Button begin_button, ground_floor_button, first_floor_button;
    private ImageView indoor_minimap_view;
    private View indoor_mode_label;
    private AutoCompleteTextView current_location_entry, destination_entry;
    private static final String MAPVIEW_BUNDLE_KEY = "MapViewBundleKey";
    private MapView map_view;
    private GoogleMap google_map;

    // Indoor minimap lookup and the plan currently on screen
    private minimap_resolver route_resolver;
    private indoor_route_plan current_plan;

    // Outdoor walking route: routing requests, entrance markers and the route line
    private final routes_repository routes_repo = new routes_repository();
    private List<block_entrance> loaded_entrances = new ArrayList<>();
    private Polyline current_route_line;
    private int latest_journey_id = 0;
    private static final int ROUTE_LINE_COLOR = 0xFF1A73E8;

    // Location settings you can tune (accuracy, update speed, reroute and arrival distances)
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 101;
    private static final float MAX_ACCEPTED_ACCURACY_METERS = 40f;
    private static final long FAST_INTERVAL_MS = 2000;
    private static final float FAST_MIN_DISTANCE_METERS = 3f;
    private static final long SLOW_INTERVAL_MS = 10000;
    private static final float SLOW_MIN_DISTANCE_METERS = 0f;
    private static final int OUT_OF_BOUNDS_READINGS_NEEDED = 2;
    private static final double OFF_ROUTE_METERS = 35;
    private static final double ARRIVAL_RADIUS_METERS = 20;
    private static final long MIN_REROUTE_GAP_MS = 15000;

    // Live location and out-of-bounds state
    private location_tracker gps_tracker;
    private Location latest_location;
    private LatLngBounds campus_bounds;
    private ImageView out_of_bounds_banner;
    private boolean is_out_of_bounds = false;
    private int out_of_bounds_readings = 0;

    // State for journeys that start from the user's GPS position
    private boolean gps_journey_active = false;
    private List<LatLng> gps_route_points;
    private LatLng gps_destination_point;
    private String gps_destination_label = "";
    private boolean route_request_in_flight = false;
    private long last_route_request_ms = 0;

    // State for journeys between blocks that start from a chosen room or entrance
    private static final double EXIT_RADIUS_METERS = 20;
    private static final int EXIT_READINGS_NEEDED = 2;
    private boolean cross_block_journey_active = false;
    private boolean waiting_to_leave_start_building = false;
    private LatLng destination_entrance_point;
    private LatLng start_entrance_point;
    private indoor_route_plan destination_plan;
    private int exit_readings = 0;

    // Page setup: finds the views, wires up the buttons and asks for location permission
    @Override
    protected void onCreate(Bundle saved_instance_state) {
        super.onCreate(saved_instance_state);

        setContentView(R.layout.campus_map);

        route_resolver = new minimap_resolver(getAssets());
        gps_tracker = new location_tracker(this, location -> handle_location_update(location));

        room_autocomplete();
        indoor_mode_controls();
        floor_buttons();

        begin_button = findViewById(R.id.begin_button);
        begin_button.setOnClickListener(view -> begin_journey());

        logout_button = findViewById(R.id.logout_button);
        home_button = findViewById(R.id.home_button);
        timetable_button = findViewById(R.id.timetable_button);
        map_view = findViewById(R.id.outdoor_map_view);

        setup_out_of_bounds_banner();
        gps_controls();

        if (!gps_tracker.has_permission()) {
            request_location_permission();
        }

        Bundle map_view_bundle = null;
        if (saved_instance_state != null) {
            map_view_bundle = saved_instance_state.getBundle(MAPVIEW_BUNDLE_KEY);
        }

        map_view.onCreate(map_view_bundle);
        map_view.getMapAsync(this);

        logout_button.setOnClickListener(view -> {
            Intent logout_intent = new Intent(campus_map.this, login.class);
            startActivity(logout_intent);
            finish();
        });

        home_button.setOnClickListener(view -> {
            Intent home_intent = new Intent(campus_map.this, home.class);
            startActivity(home_intent);
            finish();
            overridePendingTransition(0, 0);
        });

        timetable_button.setOnClickListener(view -> {
            Intent timetable_intent = new Intent(campus_map.this, timetable.class);
            startActivity(timetable_intent);
            finish();
            overridePendingTransition(0, 0);
        });
    }

    // Map setup once Google Maps has loaded: locked zoom, campus bounds and location dot
    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        google_map = map;

        try {
            boolean style_applied = google_map.setMapStyle(
                    MapStyleOptions.loadRawResourceStyle(this, R.raw.map_style)
            );
            if (!style_applied) {
                android.util.Log.e("campus_map", "Map style parsing failed.");
            }
        } catch (android.content.res.Resources.NotFoundException style_error) {
            android.util.Log.e("campus_map", "Cannot find map style resource.", style_error);
        }

        LatLng llandaff_campus = new LatLng(51.496091, -3.213050);
        float fixed_zoom = 17f;

        google_map.setMinZoomPreference(fixed_zoom);
        google_map.setMaxZoomPreference(fixed_zoom);

        UiSettings ui_settings = google_map.getUiSettings();
        ui_settings.setScrollGesturesEnabled(false);
        ui_settings.setZoomGesturesEnabled(false);
        ui_settings.setTiltGesturesEnabled(false);
        ui_settings.setZoomControlsEnabled(false);
        ui_settings.setRotateGesturesEnabled(false);
        ui_settings.setMyLocationButtonEnabled(false);

        google_map.moveCamera(CameraUpdateFactory.newLatLngZoom(llandaff_campus, fixed_zoom));

        google_map.setOnMapLoadedCallback(() -> {
            campus_bounds = google_map.getProjection().getVisibleRegion().latLngBounds;
        });

        apply_my_location_layer();

        load_entrances_from_server();
    }

    // Loads the block entrances from the database and marks them on the map
    private final entrances_repository campus_entrance_repository = new entrances_repository();

    private void load_entrances_from_server() {
        String entrances_endpoint_url = "http://IP_ADDRESS/navicampus/get_entrances.php";

        campus_entrance_repository.fetch_entrances(entrances_endpoint_url, new entrances_repository.entrance_callback() {
            @Override
            public void on_entrances_loaded(List<block_entrance> entrance_list) {
                if (entrance_list != null) {
                    loaded_entrances = new ArrayList<>(entrance_list);
                }
                show_entrance_markers(entrance_list);
            }

            @Override
            public void on_load_failed(String error_message) {
                Toast.makeText(
                        campus_map.this,
                        "Failed to load entrances: " + error_message,
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    private void show_entrance_markers(List<block_entrance> entrance_list) {
        if (google_map == null || entrance_list == null) {
            return;
        }

        for (block_entrance current_entrance : entrance_list) {
            Marker entrance_marker = google_map.addMarker(
                    new MarkerOptions()
                            .position(current_entrance.get_entrance_location())
                            .title(current_entrance.get_entrance_label())
            );

            if (entrance_marker != null) {
                entrance_marker.setTag(current_entrance);
            }
        }

        google_map.setOnMarkerClickListener(clicked_marker -> {
            Object marker_tag = clicked_marker.getTag();
            if (marker_tag instanceof block_entrance) {
                block_entrance selected_entrance = (block_entrance) marker_tag;
            }
            clicked_marker.showInfoWindow();
            return true;
        });
    }

    // Activity lifecycle: keeps the map and location updates in step with the screen
    @Override
    protected void onStart() {
        super.onStart();
        map_view.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        map_view.onResume();
        resume_location_updates();
    }

    @Override
    protected void onPause() {
        gps_tracker.stop();
        map_view.onPause();
        super.onPause();
    }

    @Override
    protected void onStop() {
        map_view.onStop();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        gps_tracker.stop();
        map_view.onDestroy();
        super.onDestroy();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        map_view.onLowMemory();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out_state) {
        super.onSaveInstanceState(out_state);
        Bundle map_view_bundle = out_state.getBundle(MAPVIEW_BUNDLE_KEY);
        if (map_view_bundle == null) {
            map_view_bundle = new Bundle();
            out_state.putBundle(MAPVIEW_BUNDLE_KEY, map_view_bundle);
        }
        map_view.onSaveInstanceState(map_view_bundle);
    }

    // Handles the answer to the location permission pop-up
    @Override
    public void onRequestPermissionsResult(
            int request_code, @NonNull String[] permissions, @NonNull int[] grant_results) {
        super.onRequestPermissionsResult(request_code, permissions, grant_results);

        if (request_code != LOCATION_PERMISSION_REQUEST_CODE) {
            return;
        }

        if (gps_tracker.has_permission()) {
            apply_my_location_layer();
            resume_location_updates();

            if (gps_switch.isChecked()) {
                start_gps_mode();
            }
        } else {
            Toast.makeText(
                    this,
                    "Precise location is needed to use the campus map.",
                    Toast.LENGTH_LONG
            ).show();
            go_back_to_previous_page();
        }
    }

    private void go_back_to_previous_page() {
        String previous_page = getIntent().getStringExtra("previous_page");
        Class<?> destination = "timetable".equals(previous_page) ? timetable.class : home.class;

        startActivity(new Intent(this, destination));
        finish();
        overridePendingTransition(0, 0);
    }

    // Rooms from the database and the start and destination search boxes
    private final rooms_repository room_repo = new rooms_repository();
    private final List<room> all_rooms = new ArrayList<>();
    private room selected_start_room;
    private room selected_end_room;
    private String rooms_endpoint_url = "http://IP_ADDRESS/navicampus/get_rooms.php";

    private void room_autocomplete() {

        current_location_entry = findViewById(R.id.current_location_entry);
        destination_entry = findViewById(R.id.destination_entry);

        current_location_entry.setThreshold(1);
        destination_entry.setThreshold(1);

        current_location_entry.setOnClickListener(view -> current_location_entry.showDropDown());
        destination_entry.setOnClickListener(view -> destination_entry.showDropDown());

        current_location_entry.setOnItemClickListener((parent, view, position, id) -> {
            selected_start_room = (room) parent.getItemAtPosition(position);
        });

        destination_entry.setOnItemClickListener((parent, view, position, id) -> {
            selected_end_room = (room) parent.getItemAtPosition(position);
        });

        load_rooms_into_autocomplete(rooms_endpoint_url, current_location_entry, destination_entry);
    }

    private void load_rooms_into_autocomplete(

            String rooms_endpoint_url, AutoCompleteTextView current_location_entry,
            AutoCompleteTextView destination_entry
    ) {
        room_repo.fetch_rooms(this.rooms_endpoint_url, new rooms_repository.room_callback() {
            @Override
            public void on_rooms_loaded(List<room> room_list) {
                all_rooms.clear();
                all_rooms.addAll(room_list);

                ArrayAdapter<room> start_adapter = new ArrayAdapter<>(
                        campus_map.this,
                        R.layout.rooms_dropdown,
                        R.id.room_row_text,
                        new ArrayList<>(all_rooms)
                );
                ArrayAdapter<room> destination_adapter = new ArrayAdapter<>(
                        campus_map.this,
                        R.layout.rooms_dropdown,
                        R.id.room_row_text,
                        new ArrayList<>(all_rooms)
                );

                current_location_entry.setAdapter(start_adapter);
                destination_adapter.notifyDataSetChanged();
                destination_entry.setAdapter(destination_adapter);
            }

            @Override
            public void on_load_failed(String error_message) {
            }
        });
    }

    // Use GPS Location switch and the location permission request
    private void gps_controls() {
        gps_switch = findViewById(R.id.gps_switch);

        gps_switch.setOnCheckedChangeListener((button_view, is_checked) -> {
            if (is_checked) {
                if (gps_tracker.has_permission()) {
                    start_gps_mode();
                } else {
                    request_location_permission();
                }
            } else {
                stop_gps_mode();
            }
        });
    }

    private void request_location_permission() {
        ActivityCompat.requestPermissions(
                this,
                new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                },
                LOCATION_PERMISSION_REQUEST_CODE
        );
    }

    private void start_gps_mode() {
        current_location_entry.dismissDropDown();
        current_location_entry.setText("GPS location", false);
        current_location_entry.setEnabled(false);
        selected_start_room = null;
    }

    private void stop_gps_mode() {
        current_location_entry.setEnabled(true);
        current_location_entry.setText("", false);
        selected_start_room = null;
    }

    // Starting, resuming and showing the live location
    private void start_tracking(long interval_ms, float min_distance_meters) {
        if (!gps_tracker.start(interval_ms, min_distance_meters)) {
            Toast.makeText(
                    this,
                    "Couldn't start location updates. Is location switched on for your phone?",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void resume_location_updates() {
        if (gps_tracker.has_permission()) {
            if (is_out_of_bounds) {
                start_tracking(SLOW_INTERVAL_MS, SLOW_MIN_DISTANCE_METERS);
            } else {
                start_tracking(FAST_INTERVAL_MS, FAST_MIN_DISTANCE_METERS);
            }
        }
    }

    @SuppressLint("MissingPermission")
    private void apply_my_location_layer() {
        if (google_map == null) {
            return;
        }

        boolean show_dot = gps_tracker.has_permission();
        try {
            google_map.setMyLocationEnabled(show_dot);
        } catch (SecurityException permission_error) {
            Log.e("campus_map", "Could not show the location dot.", permission_error);
        }
    }

    // Out-of-bounds banner, shown over the map when the user is off campus
    private void setup_out_of_bounds_banner() {
        out_of_bounds_banner = findViewById(R.id.out_of_bounds_banner);
        out_of_bounds_banner.setVisibility(View.GONE);
        out_of_bounds_banner.setClickable(true);
        out_of_bounds_banner.bringToFront();
    }

    private void enter_out_of_bounds() {
        is_out_of_bounds = true;
        out_of_bounds_banner.setVisibility(View.VISIBLE);

        start_tracking(SLOW_INTERVAL_MS, SLOW_MIN_DISTANCE_METERS);
    }

    private void leave_out_of_bounds() {
        is_out_of_bounds = false;
        out_of_bounds_readings = 0;
        out_of_bounds_banner.setVisibility(View.GONE);

        start_tracking(FAST_INTERVAL_MS, FAST_MIN_DISTANCE_METERS);
    }

    // Runs on every new location reading: out-of-bounds check, then journey updates
    private void handle_location_update(Location location) {
        if (location.hasAccuracy() && location.getAccuracy() > MAX_ACCEPTED_ACCURACY_METERS) {
            return;
        }

        latest_location = location;
        LatLng user_point = new LatLng(location.getLatitude(), location.getLongitude());

        boolean outside = campus_bounds != null && !campus_bounds.contains(user_point);
        if (outside) {
            out_of_bounds_readings++;
            if (out_of_bounds_readings >= OUT_OF_BOUNDS_READINGS_NEEDED && !is_out_of_bounds) {
                enter_out_of_bounds();
            }
            return;
        }

        out_of_bounds_readings = 0;
        if (is_out_of_bounds) {
            leave_out_of_bounds();
        }

        if (gps_journey_active) {
            update_gps_journey(user_point);
        } else if (cross_block_journey_active) {
            update_cross_block_journey(user_point);
        }
    }

    // Begin Journey button: checks the boxes, then starts the right type of journey
    private void begin_journey() {
        boolean using_gps = gps_switch.isChecked();

        boolean start_is_valid = using_gps
                || (selected_start_room != null
                && current_location_entry.getText().toString().equals(selected_start_room.toString()));
        boolean end_is_valid = selected_end_room != null
                && destination_entry.getText().toString().equals(selected_end_room.toString());

        if (!start_is_valid || !end_is_valid) {
            Toast.makeText(
                    this,
                    using_gps
                            ? "Please choose a destination from the list."
                            : "Please choose a start and a destination from the lists.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        latest_journey_id++;
        clear_route_line();
        reset_gps_journey();
        reset_cross_block_journey();

        if (using_gps) {
            begin_gps_journey();
            return;
        }

        boolean same_block = selected_start_room.get_block_name()
                .equals(selected_end_room.get_block_name());

        if (!same_block) {
            begin_cross_block_journey();
            return;
        }

        try {
            current_plan = route_resolver.resolve_same_block_route(
                    selected_start_room, selected_end_room);
        } catch (minimap_resolver.route_not_found_exception route_error) {
            Toast.makeText(this, route_error.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        show_indoor_plan();
    }

    // Helpers for finding entrances
    private boolean is_entrance(room selected_room) {
        return "ent".equals(selected_room.get_room_code());
    }

    private LatLng find_entrance_location(String block_name) {
        for (block_entrance entrance : loaded_entrances) {
            if (entrance.get_block_name().equals(block_name)) {
                return entrance.get_entrance_location();
            }
        }
        return null;
    }

    private room find_entrance_room(String block_name) {
        for (room candidate : all_rooms) {
            if (candidate.get_block_name().equals(block_name) && is_entrance(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    // Journeys between two blocks (entrance or room to entrance or room)
    private void begin_cross_block_journey() {
        String start_block = selected_start_room.get_block_name();
        String end_block = selected_end_room.get_block_name();
        LatLng start_point = find_entrance_location(start_block);
        LatLng end_point = find_entrance_location(end_block);

        if (start_point == null || end_point == null) {
            Toast.makeText(
                    this,
                    "Entrance locations haven't loaded yet. Please try again.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        boolean starts_in_room = !is_entrance(selected_start_room);
        boolean ends_in_room = !is_entrance(selected_end_room);

        indoor_route_plan start_plan = null;
        indoor_route_plan end_plan = null;
        try {
            if (starts_in_room) {
                room start_entrance_room = find_entrance_room(start_block);
                if (start_entrance_room == null) {
                    Toast.makeText(this, "No entrance found for " + start_block + ".", Toast.LENGTH_SHORT).show();
                    return;
                }
                start_plan = route_resolver.resolve_same_block_route(selected_start_room, start_entrance_room);
            }
            if (ends_in_room) {
                room end_entrance_room = find_entrance_room(end_block);
                if (end_entrance_room == null) {
                    Toast.makeText(this, "No entrance found for " + end_block + ".", Toast.LENGTH_SHORT).show();
                    return;
                }
                end_plan = route_resolver.resolve_same_block_route(end_entrance_room, selected_end_room);
            }
        } catch (minimap_resolver.route_not_found_exception route_error) {
            Toast.makeText(this, route_error.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        start_entrance_point = start_point;
        destination_entrance_point = end_point;
        destination_plan = end_plan;
        gps_destination_label = end_block;
        exit_readings = 0;

        if (starts_in_room) {
            current_plan = start_plan;
            waiting_to_leave_start_building = true;
            show_indoor_plan();
        } else if (ends_in_room) {
            current_plan = end_plan;
            prepare_indoor_plan_for_later();
        } else {
            current_plan = null;
            set_indoor_controls_available(false);
        }

        cross_block_journey_active = starts_in_room || ends_in_room;

        request_entrance_route(start_point, end_point);
    }

    // Watches the user's position to swap the minimap when they leave and open it on arrival
    private void update_cross_block_journey(LatLng user_point) {
        if (destination_plan != null
                && route_geometry.distance_meters(user_point, destination_entrance_point) <= ARRIVAL_RADIUS_METERS) {
            if (waiting_to_leave_start_building) {
                handle_left_start_building();
            }
            handle_cross_block_arrival();
            return;
        }

        if (!waiting_to_leave_start_building) {
            return;
        }

        if (route_geometry.distance_meters(user_point, start_entrance_point) <= EXIT_RADIUS_METERS) {
            exit_readings++;
            if (exit_readings >= EXIT_READINGS_NEEDED) {
                handle_left_start_building();
            }
        } else {
            exit_readings = 0;
        }
    }

    private void handle_left_start_building() {
        waiting_to_leave_start_building = false;
        exit_readings = 0;

        if (destination_plan != null) {
            current_plan = destination_plan;
            prepare_indoor_plan_for_later();
            Toast.makeText(
                    this,
                    "You've left the building. The " + gps_destination_label + " minimap is ready.",
                    Toast.LENGTH_LONG
            ).show();
        } else {
            current_plan = null;
            set_indoor_controls_available(false);
            cross_block_journey_active = false;
        }
    }

    private void handle_cross_block_arrival() {
        cross_block_journey_active = false;

        Toast.makeText(
                this,
                "You've arrived at " + gps_destination_label + ".",
                Toast.LENGTH_LONG
        ).show();

        current_plan = destination_plan;
        show_indoor_plan();
    }

    private void reset_cross_block_journey() {
        cross_block_journey_active = false;
        waiting_to_leave_start_building = false;
        destination_plan = null;
        exit_readings = 0;
    }

    // Requests and draws the outdoor line between the two entrances
    private void request_entrance_route(LatLng start_point, LatLng end_point) {
        final int journey_id = latest_journey_id;

        routes_repo.fetch_walking_route(this, start_point, end_point, new routes_repository.route_callback() {
            @Override
            public void on_route_loaded(walking_route route) {
                if (journey_id != latest_journey_id) {
                    return;
                }
                draw_route_line(route);
            }

            @Override
            public void on_route_failed(String error_message) {
                if (journey_id != latest_journey_id) {
                    return;
                }
                Log.e("campus_map", "Walking route failed: " + error_message);
                Toast.makeText(campus_map.this, error_message, Toast.LENGTH_LONG).show();
            }
        });
    }

    // Journeys that start from the user's live GPS position
    private void begin_gps_journey() {
        if (is_out_of_bounds) {
            return;
        }

        if (latest_location == null) {
            Toast.makeText(
                    this,
                    "Still finding your location. Try again in a moment.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        String destination_block = selected_end_room.get_block_name();
        LatLng destination_point = find_entrance_location(destination_block);
        if (destination_point == null) {
            Toast.makeText(
                    this,
                    "Entrance locations haven't loaded yet. Please try again.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (is_entrance(selected_end_room)) {
            current_plan = null;
            set_indoor_controls_available(false);
        } else {
            room entrance_room = find_entrance_room(destination_block);
            if (entrance_room == null) {
                Toast.makeText(
                        this,
                        "No entrance found for " + destination_block + ".",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            try {
                current_plan = route_resolver.resolve_same_block_route(entrance_room, selected_end_room);
            } catch (minimap_resolver.route_not_found_exception route_error) {
                Toast.makeText(this, route_error.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }

            prepare_indoor_plan_for_later();
        }

        gps_destination_point = destination_point;
        gps_destination_label = destination_block;
        gps_journey_active = true;
        request_gps_route(true);
    }

    private void prepare_indoor_plan_for_later() {
        set_indoor_controls_available(true);
        indoor_switch.setChecked(false);
        selected_floor = current_plan.get_start_floor();
        update_floor_button_selection(selected_floor);
    }

    private void reset_gps_journey() {
        gps_journey_active = false;
        gps_route_points = null;
        route_request_in_flight = false;
    }

    // Requesting, redrawing and finishing the live route
    private void request_gps_route(boolean announce) {
        if (!gps_journey_active || latest_location == null
                || route_request_in_flight || is_out_of_bounds) {
            return;
        }

        route_request_in_flight = true;
        last_route_request_ms = SystemClock.elapsedRealtime();

        final int journey_id = latest_journey_id;
        LatLng user_point = new LatLng(latest_location.getLatitude(), latest_location.getLongitude());

        routes_repo.fetch_walking_route(this, user_point, gps_destination_point, new routes_repository.route_callback() {
            @Override
            public void on_route_loaded(walking_route route) {
                if (journey_id != latest_journey_id) {
                    return;
                }
                route_request_in_flight = false;
                gps_route_points = route.get_points();
                redraw_gps_route();

                if (announce) {
                    int minutes = Math.max(1, Math.round(route.get_duration_seconds() / 60f));
                    Toast.makeText(
                            campus_map.this,
                            "Walking route: about " + minutes + " min (" + route.get_distance_meters() + " m)",
                            Toast.LENGTH_LONG
                    ).show();
                }
            }

            @Override
            public void on_route_failed(String error_message) {
                if (journey_id != latest_journey_id) {
                    return;
                }
                route_request_in_flight = false;
                Log.e("campus_map", "GPS route failed: " + error_message);
                if (announce) {
                    Toast.makeText(campus_map.this, error_message, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void maybe_request_new_route() {
        long now = SystemClock.elapsedRealtime();
        if (now - last_route_request_ms >= MIN_REROUTE_GAP_MS) {
            request_gps_route(false);
        }
    }

    private void update_gps_journey(LatLng user_point) {
        if (route_geometry.distance_meters(user_point, gps_destination_point) <= ARRIVAL_RADIUS_METERS) {
            handle_gps_arrival();
            return;
        }

        if (gps_route_points == null || gps_route_points.size() < 2) {
            maybe_request_new_route();
            return;
        }

        route_geometry.nearest_result nearest = redraw_gps_route();
        if (nearest != null && nearest.distance_meters > OFF_ROUTE_METERS) {
            maybe_request_new_route();
        }
    }

    private route_geometry.nearest_result redraw_gps_route() {
        if (gps_route_points == null || gps_route_points.size() < 2 || latest_location == null) {
            return null;
        }

        LatLng user_point = new LatLng(latest_location.getLatitude(), latest_location.getLongitude());
        route_geometry.nearest_result nearest =
                route_geometry.find_nearest_segment(gps_route_points, user_point);

        List<LatLng> remaining_points = new ArrayList<>();
        remaining_points.add(user_point);
        remaining_points.addAll(
                gps_route_points.subList(nearest.segment_index + 1, gps_route_points.size()));

        draw_route_points(remaining_points);
        return nearest;
    }

    private void handle_gps_arrival() {
        gps_journey_active = false;
        gps_route_points = null;
        clear_route_line();

        Toast.makeText(
                this,
                "You've arrived at " + gps_destination_label + ".",
                Toast.LENGTH_LONG
        ).show();

        if (current_plan != null) {
            show_indoor_plan();
        }
    }

    // Drawing and clearing the route line on the map
    private void draw_route_line(walking_route route) {
        if (google_map == null) {
            return;
        }

        clear_route_line();
        draw_route_points(route.get_points());

        int minutes = Math.max(1, Math.round(route.get_duration_seconds() / 60f));
        Toast.makeText(
                this,
                "Walking route: about " + minutes + " min (" + route.get_distance_meters() + " m)",
                Toast.LENGTH_LONG
        ).show();
    }

    private void draw_route_points(List<LatLng> points) {
        if (google_map == null) {
            return;
        }

        if (current_route_line == null) {
            current_route_line = google_map.addPolyline(
                    new PolylineOptions()
                            .addAll(points)
                            .width(14f)
                            .color(ROUTE_LINE_COLOR)
            );
        } else {
            current_route_line.setPoints(points);
        }
    }

    private void clear_route_line() {
        if (current_route_line != null) {
            current_route_line.remove();
            current_route_line = null;
        }
    }

    // Indoor mode: the switch, floor buttons and minimap image
    private void indoor_mode_controls() {

        indoor_mode_label = findViewById(R.id.indoor_mode_label);
        indoor_switch = findViewById(R.id.indoor_switch);
        ground_floor_button = findViewById(R.id.ground_floor_button);
        first_floor_button = findViewById(R.id.first_floor_button);
        indoor_minimap_view = findViewById(R.id.indoor_minimap_view);

        indoor_switch.setOnCheckedChangeListener((button_view, is_checked) -> {
            apply_indoor_mode_visibility(is_checked);

            if (is_checked) {
                show_floor(selected_floor);
            }
        });

        set_indoor_controls_available(false);
    }

    private void set_indoor_controls_available(boolean is_available) {
        int control_visibility = is_available ? View.VISIBLE : View.GONE;
        indoor_mode_label.setVisibility(control_visibility);
        indoor_switch.setVisibility(control_visibility);

        if (!is_available) {
            indoor_switch.setChecked(false);
            apply_indoor_mode_visibility(false);
        }
    }

    private void show_indoor_plan() {
        set_indoor_controls_available(true);
        selected_floor = current_plan.get_start_floor();

        if (indoor_switch.isChecked()) {
            show_floor(selected_floor);
        } else {
            indoor_switch.setChecked(true);
        }
    }

    private void apply_indoor_mode_visibility(boolean is_indoor_enabled) {
        int indoor_visibility = is_indoor_enabled ? View.VISIBLE : View.GONE;

        ground_floor_button.setVisibility(indoor_visibility);
        first_floor_button.setVisibility(indoor_visibility);
        indoor_minimap_view.setVisibility(indoor_visibility);
    }

    // Loading minimap images and switching floors
    private void load_minimap_from_assets(String asset_path) {
        try (InputStream input_stream = getAssets().open(asset_path)) {
            Bitmap floor_bitmap = BitmapFactory.decodeStream(input_stream);
            indoor_minimap_view.setImageBitmap(floor_bitmap);
        } catch (IOException error) {
            Log.e("campus_map", "Could not load minimap: " + asset_path, error);
            Toast.makeText(this, "Could not load minimap image.", Toast.LENGTH_SHORT).show();
        }
    }

    private int selected_floor = 0;

    private void floor_buttons() {
        ground_floor_button.setOnClickListener(view -> show_floor(0));
        first_floor_button.setOnClickListener(view -> show_floor(1));
    }

    private void show_floor(int floor) {
        selected_floor = floor;
        update_floor_button_selection(floor);

        if (current_plan != null) {
            load_minimap_from_assets(current_plan.get_path_for_floor(floor));
        }
    }

    private void update_floor_button_selection(int active_floor) {
        ground_floor_button.setSelected(active_floor == 0);
        first_floor_button.setSelected(active_floor == 1);
    }

}
