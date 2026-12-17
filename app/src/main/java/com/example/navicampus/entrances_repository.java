package com.example.navicampus; // update to match your package

//All imports required to retrieve all of the entrances from the database
import android.os.Handler;
import android.os.Looper;
import com.google.android.gms.maps.model.LatLng;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class entrances_repository {

    public interface entrance_callback {
        void on_entrances_loaded(List<block_entrance> entrance_list);
        void on_load_failed(String error_message);
    }

    private final ExecutorService background_executor = Executors.newSingleThreadExecutor(); //Variable for the thread executor
    private final Handler main_handler = new Handler(Looper.getMainLooper()); //Variable for the request handler

    public void fetch_entrances(String endpoint_url, entrance_callback callback) { //Function that fetches all of the entrances from the database
        background_executor.execute(() -> { //Gets the thread executor to execute
            HttpURLConnection http_connection = null; //Establishes the http connection as null to start with
            try {
                URL request_url = new URL(endpoint_url); //Establishes the target URL for the request
                http_connection = (HttpURLConnection) request_url.openConnection(); //Uses http connection to establish a connection with the URL
                http_connection.setRequestMethod("GET"); //Sets the request method as GET
                http_connection.setConnectTimeout(5000);
                http_connection.setReadTimeout(5000);

                int response_code = http_connection.getResponseCode(); //Variable for the response code received from http connection
                if (response_code != HttpURLConnection.HTTP_OK) { //Returns an error code if HTTP_OK is not received
                    post_error(callback, "HTTP error code: " + response_code);
                    return;
                }

                BufferedReader response_reader = new BufferedReader( //Reads the data received from the http request
                        new InputStreamReader(http_connection.getInputStream(), StandardCharsets.UTF_8)
                );
                StringBuilder raw_response = new StringBuilder(); //Builds a string for all of the data received
                String response_line;
                while ((response_line = response_reader.readLine()) != null) { //Appends the data if the string is empty
                    raw_response.append(response_line);
                }
                response_reader.close(); //Closes the response reader

                JSONObject root_json = new JSONObject(raw_response.toString()); //Declares the JSON object with the data stored in the string builder
                JSONArray entrances_array = root_json.getJSONArray("entrances"); //Stores the data as an array

                //Organises the data in the array into fields.
                List<block_entrance> parsed_entrances = new ArrayList<>();
                for (int index = 0; index < entrances_array.length(); index++) {
                    JSONObject entrance_json = entrances_array.getJSONObject(index);
                    String entrance_id = entrance_json.getString("entrance_id");
                    String block_name = entrance_json.getString("block_name");
                    String entrance_label = entrance_json.getString("entrance_label");
                    double latitude = entrance_json.getDouble("latitude");
                    double longitude = entrance_json.getDouble("longitude");

                    parsed_entrances.add(new block_entrance( //Creates a new entrance in the entrances class using the data from the JSON array.
                            entrance_id,
                            block_name,
                            entrance_label,
                            new LatLng(latitude, longitude)
                    ));
                }

                main_handler.post(() -> callback.on_entrances_loaded(parsed_entrances)); //The request handler posts the data to on_entrances_loaded.
            } catch (Exception fetch_error) {
                post_error(callback, fetch_error.getMessage()); //posts an error message if there is an issue.
            } finally {
                if (http_connection != null) {
                    http_connection.disconnect(); //ends the http connection
                }
            }
        });
    }

    private void post_error(entrance_callback callback, String error_message) {
        main_handler.post(() -> callback.on_load_failed(
                error_message != null ? error_message : "Unknown network/JSON error" //posts an error message if the connection with the database failed to start.
        ));
    }
}
