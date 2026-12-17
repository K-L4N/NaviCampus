package com.example.navicampus;

public class indoor_route_plan { //Creates a class for the indoor route plans

    //Variable for the indoor route plans
    private final String block_name;
    private final String ground_floor_path;
    private final String first_floor_path;
    private final int start_floor;

    public indoor_route_plan( //Establishes the attributes of a indoor route plan object
            String block_name,
            String ground_floor_path,
            String first_floor_path,
            int start_floor
    ) {
        this.block_name = block_name;
        this.ground_floor_path = ground_floor_path;
        this.first_floor_path = first_floor_path;
        this.start_floor = start_floor;
    }

    //Stores the data received from other java files into the object
    public String get_block_name() { return block_name; }

    public int get_start_floor() { return start_floor; }

    public String get_path_for_floor(int floor) {
        return floor == 0 ? ground_floor_path : first_floor_path; //boolean which decides which floors are involved in the indoor route
    }
}
