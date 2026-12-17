package com.example.navicampus;

//All imports required to retrieve all of the rooms from the database
import android.os.Handler;
import android.os.Looper;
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

public class rooms_repository {

    public interface room_callback {
        void on_rooms_loaded(List<room> room_list);
        void on_load_failed(String error_message);
    }

    private final ExecutorService background_executor = Executors.newSingleThreadExecutor(); //Variable for the thread executor
    private final Handler main_handler = new Handler(Looper.getMainLooper()); //Variable for the request handler

    public void fetch_rooms(String endpoint_url, room_callback callback) { //Function that fetches all of the rooms from the database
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
                JSONArray rooms_array = root_json.getJSONArray("rooms"); //Stores the data as an array

                //Organises the data in the array into fields.
                List<room> parsed_rooms = new ArrayList<>();
                for (int index = 0; index < rooms_array.length(); index++) {
                    JSONObject room_json = rooms_array.getJSONObject(index);
                    int room_id = room_json.getInt("id");
                    String room_code = room_json.getString("room_code");
                    String room_name = room_json.getString("room_name");
                    String block_name = room_json.getString("block_name");
                    int floor = room_json.getInt("floor");

                    parsed_rooms.add(new room( //Creates a new room in the room class using the data from the JSON array.
                            room_id,
                            room_code,
                            room_name,
                            block_name,
                            floor
                    ));
                }

                main_handler.post(() -> callback.on_rooms_loaded(parsed_rooms)); //The request handler posts the data to on_rooms_loaded.
            } catch (Exception fetch_error) {
                post_error(callback, fetch_error.getMessage()); //posts an error message if there is an issue.
            } finally {
                if (http_connection != null) {
                    http_connection.disconnect(); //ends the http connection
                }
            }
        });
    }

    private void post_error(room_callback callback, String error_message) {
        main_handler.post(() -> callback.on_load_failed(
                error_message != null ? error_message : "Unknown network/JSON error" //posts an error message if the connection with the database failed to start.
        ));
    }
}