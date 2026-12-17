package com.example.navicampus;

import android.content.res.AssetManager;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class minimap_resolver {

    public static class route_not_found_exception extends Exception {
        public route_not_found_exception(String message) {
            super(message); //is used when no route has been found for the inputted data.
        }
    }

    private static final String MINIMAPS_ROOT = "Minimaps"; //Establishes the parent folder used in the file path
    private static final String STAIRS_CODE = "stairs"; //Is used when the route involves multiple floors

    private final AssetManager asset_manager; //Creates an asset manager variable

    public minimap_resolver(AssetManager asset_manager) {
        this.asset_manager = asset_manager;
    }

    public indoor_route_plan resolve_same_block_route(room start_room, room end_room) //This is used for routes that stay within the same block
            throws route_not_found_exception { //

        String block_name = start_room.get_block_name(); //Retrieves the block of the starting location

        if (!block_name.equals(end_room.get_block_name())) {
            throw new route_not_found_exception("Start and destination are in different blocks."); //is used when the starting location and destination are in different blocks.
        }
        if (start_room.get_room_id() == end_room.get_room_id()) {
            throw new route_not_found_exception("Start and destination are the same place."); //is used if the user tries entering the same location for both inputs.
        }

        //Retrieves the floors that the locations reside within.
        int start_floor = start_room.get_floor();
        int end_floor = end_room.get_floor();

        String folder_path = MINIMAPS_ROOT + "/" + block_name; //Establishes the folder that the route image is stored in.
        Set<String> available_files = list_files(folder_path);

        //Establishes the location of the images that correlate with each floor
        String ground_floor_path = plain_plan_path(folder_path, block_name, 0);
        String first_floor_path = plain_plan_path(folder_path, block_name, 1);

        if (start_floor == end_floor) {
            String route_file = find_route_file(
                    available_files, start_room.get_room_code(), end_room.get_room_code()); //Resolves the route when both rooms are on the same floor.
            if (route_file == null) {
                throw route_missing(start_room, end_room); //throws this exception if no route file is found for the request.
            }

            String route_path = folder_path + "/" + route_file; //Creates the entire file path by combining the folder path and the route file
            if (start_floor == 0) { //if the starting floor is 0, the route path is specifically used for the ground floor.
                ground_floor_path = route_path;
            } else {
                first_floor_path = route_path; //same for the first floor
            }
        } else { //Works out which rooms belong to which floor
            room lower_room = start_floor < end_floor ? start_room : end_room;
            room upper_room = start_floor < end_floor ? end_room : start_room;

            String lower_file = find_route_file( //if the route goes through multiple floors, the stairs code is included in the route file
                    available_files, lower_room.get_room_code(), STAIRS_CODE);
            String upper_file = find_route_file(
                    available_files, STAIRS_CODE, upper_room.get_room_code());
            if (lower_file == null || upper_file == null) {
                throw route_missing(start_room, end_room);
            }

            //establishes the exact file path for each of the files involved in the cross-floor journey.
            ground_floor_path = folder_path + "/" + lower_file;
            first_floor_path = folder_path + "/" + upper_file;
        }

        return new indoor_route_plan(block_name, ground_floor_path, first_floor_path, start_floor); //returns the data to the indoor route plan object
    }

    private String find_route_file(Set<String> available_files, String place_a, String place_b) { //pieces the route file together using the starting room and destination room.
        String forward_name = place_a + "-" + place_b + ".png";
        if (available_files.contains(forward_name)) {
            return forward_name;
        }

        String reverse_name = place_b + "-" + place_a + ".png"; //or finds it the other way around
        if (available_files.contains(reverse_name)) {
            return reverse_name;
        }

        return null;
    }

    private String plain_plan_path(String folder_path, String block_name, int floor) { //Establishes the file path for a plain floor plan for routes that don't involve the floor
        String block_prefix = block_name.replace(" ", "");
        String file_name = floor == 0
                ? block_prefix + "GroundFloor.png"
                : block_prefix + "Floor1.png";
        return folder_path + "/" + file_name;
    }

    private Set<String> list_files(String folder_path) throws route_not_found_exception { //Error handling for if the minimaps cant be found or if the folders cannot be read.
        try {
            String[] file_names = asset_manager.list(folder_path);
            if (file_names == null || file_names.length == 0) {
                throw new route_not_found_exception("No minimaps found in " + folder_path + ".");
            }
            return new HashSet<>(Arrays.asList(file_names));
        } catch (IOException list_error) {
            throw new route_not_found_exception("Could not read the minimaps folder.");
        }
    }

    private route_not_found_exception route_missing(room start_room, room end_room) {
        return new route_not_found_exception(
                "No minimap found for " + start_room.get_room_code()
                        + " to " + end_room.get_room_code() + "."); //used if no minimaps can be found for the inputted data.
    }
}
