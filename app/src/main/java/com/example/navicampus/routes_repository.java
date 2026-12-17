package com.example.navicampus;

//All imports required for the routes repository
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import com.google.android.gms.maps.model.LatLng;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class routes_repository {

    public interface route_callback {
        void on_route_loaded(walking_route route);
        void on_route_failed(String error_message);
    }

    private static final String ROUTES_URL = "https://routes.googleapis.com/directions/v2:computeRoutes"; //Stores the URL for the Routes API

    private static final String FIELD_MASK = "routes.duration,routes.distanceMeters,routes.polyline.encodedPolyline"; //Stores the data of the distance away from the destination, the duration of the journey and the polyline.

    private static final String API_KEY_META_NAME = "com.google.android.geo.API_KEY"; //Stores the API key from the meta data tag in android manifest.

    private final ExecutorService background_executor = Executors.newSingleThreadExecutor(); //Variable for the thread executor
    private final Handler main_handler = new Handler(Looper.getMainLooper()); //Variable for the request handler

    public void fetch_walking_route( //Function that retrieves the data for the walking route from the API and stores it.
            Context context,
            LatLng origin,
            LatLng destination,
            route_callback callback
    ) {
        Context app_context = context.getApplicationContext();

        background_executor.execute(() -> { //Gets the thread executor to execute
            HttpURLConnection http_connection = null; //Establishes the http connection as null to start with
            try {
                String api_key = read_api_key(app_context); //Retrieves the API key from app context
                if (api_key == null || api_key.isEmpty()) {
                    post_error(callback, "Could not find the Google Maps API key in the app manifest."); //posts an error message if no API Key is retrieved
                    return;
                }

                //Stores the starting location and destination in a JSON Object
                JSONObject request_body = new JSONObject();
                request_body.put("origin", waypoint_json(origin));
                request_body.put("destination", waypoint_json(destination));
                request_body.put("travelMode", "WALK"); //Sets the travel mode as walking

                http_connection = (HttpURLConnection) new URL(ROUTES_URL).openConnection(); //Establishes the target URL for the request
                http_connection.setRequestMethod("POST"); //Sets the request method as POST
                http_connection.setConnectTimeout(5000);
                http_connection.setReadTimeout(5000);
                http_connection.setDoOutput(true);

                //Sets the properties for the request
                http_connection.setRequestProperty("Content-Type", "application/json");
                http_connection.setRequestProperty("X-Goog-Api-Key", api_key);
                http_connection.setRequestProperty("X-Goog-FieldMask", FIELD_MASK);
                http_connection.setRequestProperty("X-Android-Package", app_context.getPackageName());
                String certificate_sha1 = read_certificate_sha1(app_context); //Retrieves the SHA1 of the application ready to be used by the API.

                if (certificate_sha1 != null) {
                    http_connection.setRequestProperty("X-Android-Cert", certificate_sha1); //Sets the SHA1 if the variable doesn't come back empty
                }

                try (OutputStream output_stream = http_connection.getOutputStream()) {
                    output_stream.write(request_body.toString().getBytes(StandardCharsets.UTF_8)); //Stores the data from the request body into an output stream
                }

                int response_code = http_connection.getResponseCode(); //Variable for the response code received from http connection
                InputStream response_stream = response_code == HttpURLConnection.HTTP_OK
                        ? http_connection.getInputStream()
                        : http_connection.getErrorStream();
                String raw_response = read_all(response_stream); //Stores the data from the response stream into teh raw response variable

                if (response_code != HttpURLConnection.HTTP_OK) {
                    post_error(callback, describe_error(response_code, raw_response)); //posts an error if response code is not HTTP_OK
                    return;
                }

                walking_route parsed_route = parse_route(raw_response); //Creates a new walking route object using parsed data from the raw response
                if (parsed_route == null) {
                    post_error(callback, "No walking route was found between those entrances."); //if no data is stored from raw response, error message appears
                    return;
                }

                main_handler.post(() -> callback.on_route_loaded(parsed_route)); //The request handler posts the data to on_route_loaded.
            } catch (Exception fetch_error) {
                post_error(callback, fetch_error.getMessage()); //posts an error message if there is an issue.
            } finally {
                if (http_connection != null) {
                    http_connection.disconnect(); //ends the http connection
                }
            }
        });
    }

    private JSONObject waypoint_json(LatLng point) throws Exception { //Creates a new JSON object for the way point and stores the latitude and longitude
        JSONObject lat_lng_json = new JSONObject();
        lat_lng_json.put("latitude", point.latitude);
        lat_lng_json.put("longitude", point.longitude);

        JSONObject location_json = new JSONObject(); //Stores the lng and lat as a single location JSON object
        location_json.put("latLng", lat_lng_json);

        JSONObject waypoint_json = new JSONObject(); //Stores the location into waypoint_json
        waypoint_json.put("location", location_json);
        return waypoint_json;
    }

    private walking_route parse_route(String raw_response) throws Exception {
        JSONObject root_json = new JSONObject(raw_response); //stores the raw response into a json object called root_json
        JSONArray routes_array = root_json.optJSONArray("routes"); //stores the data for the routes into a json array
        if (routes_array == null || routes_array.length() == 0) {
            return null; //returns nothing if the json array is empty
        }

        JSONObject first_route = routes_array.getJSONObject(0); //JSON object for the first route that is displayed on screen
        String encoded_polyline = first_route //creates a variable for the polyline and makes it equal to the data for the first route.
                .getJSONObject("polyline")
                .getString("encodedPolyline");
        int distance_meters = first_route.optInt("distanceMeters", 0); //stores the distance of the route in a variable

        String duration_text = first_route.optString("duration", "0s"); //stores the duration of the route as a string
        int duration_seconds = (int) Math.round(Double.parseDouble(duration_text.replace("s", ""))); //replaces the the text in duration_text with actually numerical duration

        return new walking_route(decode_polyline(encoded_polyline), distance_meters, duration_seconds); //Returns all of the data for the route
    }

    //Turns the route data into an actual polyline ready to be displayed on screen.
    private List<LatLng> decode_polyline(String encoded_polyline) {
        List<LatLng> decoded_points = new ArrayList<>();
        int index = 0;
        int latitude = 0;
        int longitude = 0;

        while (index < encoded_polyline.length()) {
            int chunk;
            int shift = 0;
            int result = 0;
            do {
                chunk = encoded_polyline.charAt(index++) - 63;
                result |= (chunk & 0x1f) << shift;
                shift += 5;
            } while (chunk >= 0x20);
            latitude += ((result & 1) != 0) ? ~(result >> 1) : (result >> 1);

            shift = 0;
            result = 0;
            do {
                chunk = encoded_polyline.charAt(index++) - 63;
                result |= (chunk & 0x1f) << shift;
                shift += 5;
            } while (chunk >= 0x20);
            longitude += ((result & 1) != 0) ? ~(result >> 1) : (result >> 1);

            decoded_points.add(new LatLng(latitude / 1e5, longitude / 1e5));
        }

        return decoded_points;
    }

    private String read_api_key(Context context) { //Reads the API key stored in android manifest
        try {
            ApplicationInfo app_info = context.getPackageManager().getApplicationInfo(
                    context.getPackageName(), PackageManager.GET_META_DATA);
            if (app_info.metaData == null) {
                return null; //Returns nothing if nothing is found in the meta data tag
            }
            return app_info.metaData.getString(API_KEY_META_NAME);
        } catch (PackageManager.NameNotFoundException name_error) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private String read_certificate_sha1(Context context) { //Retrieves the SHA1 certificate from the package manager
        try {
            PackageManager package_manager = context.getPackageManager();
            String package_name = context.getPackageName();
            Signature[] signatures;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo package_info = package_manager.getPackageInfo(
                        package_name, PackageManager.GET_SIGNING_CERTIFICATES);
                signatures = package_info.signingInfo.getApkContentsSigners();
            } else {
                PackageInfo package_info = package_manager.getPackageInfo(
                        package_name, PackageManager.GET_SIGNATURES);
                signatures = package_info.signatures;
            }

            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(signatures[0].toByteArray());

            StringBuilder hex_text = new StringBuilder();
            for (byte hash_byte : hash) {
                hex_text.append(String.format("%02X", hash_byte));
            }
            return hex_text.toString();
        } catch (Exception cert_error) {
            return null;
        }
    }

    private String read_all(InputStream input_stream) throws IOException {
        if (input_stream == null) {
            return ""; //if the input stream is empty, return nothing
        }

        StringBuilder raw_response = new StringBuilder(); //Creates a new string builder for the raw response data
        try (BufferedReader response_reader = new BufferedReader( //Reads the data received from the http request
                new InputStreamReader(input_stream, StandardCharsets.UTF_8))) {
            String response_line;
            while ((response_line = response_reader.readLine()) != null) { //Appends the data if the string is empty
                raw_response.append(response_line);
            }
        }
        return raw_response.toString(); //Returns the raw response data
    }

    private String describe_error(int response_code, String raw_response) { //Generates error using the response code, API message and a hint.
        String api_message = "";
        try {
            JSONObject error_json = new JSONObject(raw_response).getJSONObject("error");
            api_message = error_json.optString("message", "");
        } catch (Exception parse_error) {
        }

        String hint = "";
        if (response_code == 403) {
            hint = " (Check that the Routes API is enabled and that this API key is allowed to use it.)";
        }

        return "Route request failed (" + response_code + "): " + api_message + hint;
    }

    private void post_error(route_callback callback, String error_message) {
        main_handler.post(() -> callback.on_route_failed(
                error_message != null ? error_message : "Unknown network/JSON error" //posts an error message if the connection with the database failed to start.
        ));
    }
}
